package com.fieldcam.gpsmapcamera.stamp

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.fieldcam.gpsmapcamera.data.FileNameBuilder
import com.fieldcam.gpsmapcamera.model.AppSettings
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SensorState
import com.fieldcam.gpsmapcamera.model.StampConfig
import com.fieldcam.gpsmapcamera.model.StampPosition
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.model.WeatherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

data class PickedVideoMetadata(
  val width: Int,
  val height: Int,
  val rotationDeg: Int,
  val durationMs: Long,
  val timestampMs: Long?,
  val latLng: Pair<Double, Double>?,
)

object VideoStampProcessor {

  fun isVideoUri(context: Context, uri: Uri): Boolean {
    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
    if (mime.startsWith("video/")) return true
    if (mime.startsWith("image/")) return false
    val s = uri.toString().lowercase(Locale.US)
    return s.contains("/video/") || s.endsWith(".mp4") || s.endsWith(".mov") || s.endsWith(".mkv")
  }

  fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
  }

  suspend fun readVideoMetadata(context: Context, uri: Uri): PickedVideoMetadata? =
    withContext(Dispatchers.IO) {
      runCatching {
        val mmr = MediaMetadataRetriever()
        mmr.setDataSource(context, uri)
        val rawW = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
        val rawH = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
        val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val dateRaw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
        val locRaw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
        mmr.release()

        val uprightW = if (rot == 90 || rot == 270) rawH else rawW
        val uprightH = if (rot == 90 || rot == 270) rawW else rawH

        val ts = dateRaw?.let { raw ->
          runCatching {
            SimpleDateFormat("yyyyMMdd'T'HHmmss.SSS'Z'", Locale.US).apply {
              timeZone = TimeZone.getTimeZone("UTC")
            }.parse(raw)?.time
          }.getOrNull() ?: runCatching {
            SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).parse(raw)?.time
          }.getOrNull()
        }

        val latLng = locRaw?.let { iso ->
          val m = Regex("([+-]\\d+\\.\\d+)([+-]\\d+\\.\\d+)").find(iso)
          if (m != null) {
            val lat = m.groupValues[1].toDoubleOrNull()
            val lng = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null) lat to lng else null
          } else null
        }

        PickedVideoMetadata(
          width = uprightW.coerceAtLeast(360),
          height = uprightH.coerceAtLeast(360),
          rotationDeg = rot,
          durationMs = dur,
          timestampMs = ts,
          latLng = latLng,
        )
      }.getOrNull()
    }

  suspend fun renderVideoStampPreview(
    context: Context,
    sourceUri: Uri,
    config: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
  ): Bitmap? = withContext(Dispatchers.IO) {
    val frame = runCatching {
      val mmr = MediaMetadataRetriever()
      mmr.setDataSource(context, sourceUri)
      val bmp = mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
      mmr.release()
      bmp
    }.getOrNull() ?: return@withContext null

    val scale = if (frame.width > 1080) 1080f / frame.width.toFloat() else 1f
    val previewW = (frame.width * scale).toInt().coerceAtLeast(360)
    val previewH = (frame.height * scale).toInt().coerceAtLeast(360)
    val base = if (frame.width != previewW) {
      Bitmap.createScaledBitmap(frame, previewW, previewH, true).also { frame.recycle() }
    } else {
      frame
    }

    val mapThumb = if (config.showMap && config.template !in setOf(StampTemplateType.QR_CODE, StampTemplateType.NAVIGATION_COMPASS)) {
      MiniMapFetcher.fetchMapThumbnail(
        resolvedLoc.latitude,
        resolvedLoc.longitude,
        config.mapZoom,
        config.mapStyle,
        context,
      )
    } else null

    val stampBmp = StampBitmapRenderer.renderStampBitmap(
      context = context,
      targetWidth = base.width,
      config = config,
      resolvedLoc = resolvedLoc,
      live = live,
      weather = weather,
      sensors = sensors,
      mapThumb = mapThumb,
      isFrontCamera = false,
      timestampMs = timestampMs,
      targetHeight = base.height,
    )

    val out = base.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)
    val topY = if (config.position == StampPosition.TOP) 0f else (out.height - stampBmp.height).toFloat().coerceAtLeast(0f)
    canvas.drawBitmap(stampBmp, 0f, topY, null)
    stampBmp.recycle()
    base.recycle()
    out
  }

  @OptIn(UnstableApi::class)
  suspend fun stampExistingVideo(
    context: Context,
    sourceUri: Uri,
    settings: AppSettings,
    stampConfig: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
    onProgress: (Int) -> Unit = {},
  ): Uri? {
    val meta = readVideoMetadata(context, sourceUri)
    val uprightW = (meta?.width ?: 1080).coerceAtLeast(360)
    val uprightH = (meta?.height ?: 1920).coerceAtLeast(360)

    val mapThumb = if (stampConfig.showMap && stampConfig.template !in setOf(StampTemplateType.QR_CODE, StampTemplateType.NAVIGATION_COMPASS)) {
      MiniMapFetcher.fetchMapThumbnail(
        resolvedLoc.latitude,
        resolvedLoc.longitude,
        stampConfig.mapZoom,
        stampConfig.mapStyle,
        context,
      )
    } else null

    val overlayBmp = withContext(Dispatchers.Default) {
      val stampBmp = StampBitmapRenderer.renderStampBitmap(
        context = context,
        targetWidth = uprightW,
        config = stampConfig,
        resolvedLoc = resolvedLoc,
        live = live,
        weather = weather,
        sensors = sensors,
        mapThumb = mapThumb,
        isFrontCamera = false,
        timestampMs = timestampMs,
        targetHeight = uprightH,
      )
      val fullOverlay = Bitmap.createBitmap(uprightW, uprightH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(fullOverlay)
      val topY = if (stampConfig.position == StampPosition.TOP) {
        0f
      } else {
        (uprightH - stampBmp.height).toFloat().coerceAtLeast(0f)
      }
      canvas.drawBitmap(stampBmp, 0f, topY, null)
      stampBmp.recycle()
      fullOverlay
    }

    val tempOutFile = File(context.cacheDir, "vid_stamp_${System.currentTimeMillis()}.mp4")
    if (tempOutFile.exists()) tempOutFile.delete()

    val transcodeSuccess = try {
      withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
          val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(overlayBmp)
          val overlayEffect = OverlayEffect(listOf(bitmapOverlay))
          val effects = Effects(emptyList(), listOf(overlayEffect))
          val editedItem = EditedMediaItem.Builder(Media3Item.fromUri(sourceUri))
            .setEffects(effects)
            .build()

          val transformer = Transformer.Builder(context)
            .setLooper(Looper.getMainLooper())
            .addListener(object : Transformer.Listener {
              override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                onProgress(100)
                if (cont.isActive) cont.resume(true)
              }

              override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
              ) {
                exportException.printStackTrace()
                if (cont.isActive) cont.resume(false)
              }
            })
            .build()

          val progressHolder = ProgressHolder()
          val progressJob = launch {
            while (isActive && cont.isActive) {
              val state = transformer.getProgress(progressHolder)
              if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                onProgress(progressHolder.progress.coerceIn(0, 99))
              }
              delay(180L)
            }
          }

          cont.invokeOnCancellation {
            progressJob.cancel()
            Handler(Looper.getMainLooper()).post {
              runCatching { transformer.cancel() }
            }
          }

          transformer.start(editedItem, tempOutFile.absolutePath)
        }
      }
    } finally {
      if (!overlayBmp.isRecycled) overlayBmp.recycle()
    }

    if (!transcodeSuccess || !tempOutFile.exists() || tempOutFile.length() <= 0L) {
      tempOutFile.delete()
      return null
    }

    return withContext(Dispatchers.IO) {
      val baseName = FileNameBuilder.buildMediaFileName(
        settings.fileNameConfig.copy(prefix = "VID"),
        resolvedLoc,
        stampConfig.noteText,
        stampConfig.fullPlusCode,
      ) + "_STAMP.mp4"

      val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, baseName)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(
          MediaStore.Video.Media.RELATIVE_PATH,
          "${Environment.DIRECTORY_MOVIES}/GPS Map Camera/${settings.activeFolderName}",
        )
        put(MediaStore.Video.Media.DATE_TAKEN, timestampMs)
        put(MediaStore.Video.Media.IS_PENDING, 1)
      }

      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
      if (uri != null) {
        runCatching {
          resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(tempOutFile).use { input ->
              input.copyTo(out, 32 * 1024)
            }
          }
          values.clear()
          values.put(MediaStore.Video.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
        }.onFailure {
          resolver.delete(uri, null, null)
          tempOutFile.delete()
          return@withContext null
        }
      }
      tempOutFile.delete()
      uri
    }
  }
}
