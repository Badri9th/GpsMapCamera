package com.fieldcam.gpsmapcamera.data

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import com.fieldcam.gpsmapcamera.model.CameraAspectRatio
import com.fieldcam.gpsmapcamera.model.VideoQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class PhotoResolutionOption(
  val key: String,
  val width: Int,
  val height: Int,
  val label: String,
  val detail: String,
)

data class DeviceCameraSpecs(
  val isFront: Boolean,
  val lensLabel: String,
  val photoResolutions: List<PhotoResolutionOption>,
  val videoQualities: List<VideoQualityOption>,
  val fpsByVideoQuality: Map<VideoQualityOption, List<Int>>,
  val maxPhotoSummary: String,
  val maxVideoSummary: String,
  val maxFpsSummary: String,
) {
  fun supportedFpsFor(quality: VideoQualityOption): List<Int> =
    fpsByVideoQuality[quality] ?: listOf(0, 30)
}

object CameraCapabilitiesHelper {

  fun parseResolutionKey(key: String): Size? {
    if (key.isBlank() || key == "AUTO") return null
    val parts = key.split("x", "X", "×")
    if (parts.size != 2) return null
    val w = parts[0].trim().toIntOrNull() ?: return null
    val h = parts[1].trim().toIntOrNull() ?: return null
    return if (w > 0 && h > 0) Size(w, h) else null
  }

  fun filterResolutionsForAspect(
    allOptions: List<PhotoResolutionOption>,
    aspectRatio: CameraAspectRatio,
  ): List<PhotoResolutionOption> {
    val nonAuto = allOptions.filter { it.key != "AUTO" }
    val matchedRaw = when (aspectRatio) {
      CameraAspectRatio.RATIO_16_9 -> nonAuto.filter { it.detail == "16:9" }
      CameraAspectRatio.RATIO_4_3 -> nonAuto.filter { it.detail == "4:3" }
      CameraAspectRatio.RATIO_1_1 -> {
        val nativeSquare = nonAuto.filter { it.detail == "1:1" }
        if (nativeSquare.isNotEmpty()) {
          nativeSquare
        } else {
          // Derive exact cropped square dimensions from 4:3 (or fallback) hardware streams
          val base = nonAuto.filter { it.detail == "4:3" }.ifEmpty { nonAuto }
          base.map { opt ->
            val sq = minOf(opt.width, opt.height)
            val sqMp = (sq.toDouble() * sq.toDouble()) / 1_000_000.0
            val mpText = if (sqMp >= 10.0) {
              String.format(Locale.US, "%.0f MP", sqMp)
            } else {
              String.format(Locale.US, "%.1f MP", sqMp)
            }
            opt.copy(
              label = "$mpText (${sq}×${sq})",
              detail = "1:1 Crop",
            )
          }
        }
      }
    }

    val sorted = matchedRaw.ifEmpty { nonAuto }
      .sortedByDescending { opt ->
        if (aspectRatio == CameraAspectRatio.RATIO_1_1) {
          val sq = minOf(opt.width, opt.height).toLong()
          sq * sq
        } else {
          opt.width.toLong() * opt.height.toLong()
        }
      }

    // Curate only common & well-spaced tiers (max 4 options) to avoid cluttered 15+ item lists.
    val curated = mutableListOf<PhotoResolutionOption>()
    var lastPixels = Long.MAX_VALUE
    for (opt in sorted) {
      val pixels = if (aspectRatio == CameraAspectRatio.RATIO_1_1) {
        val sq = minOf(opt.width, opt.height).toLong()
        sq * sq
      } else {
        opt.width.toLong() * opt.height.toLong()
      }
      if (curated.isEmpty() || pixels <= (lastPixels * 0.68).toLong()) {
        curated += opt
        lastPixels = pixels
        if (curated.size >= 4) break
      }
    }

    val bestOpt = curated.firstOrNull()
    val autoLabel = if (bestOpt != null) {
      "Best • ${bestOpt.label}"
    } else {
      when (aspectRatio) {
        CameraAspectRatio.RATIO_4_3 -> "Best (4:3 Max)"
        CameraAspectRatio.RATIO_16_9 -> "Best (16:9 Max)"
        CameraAspectRatio.RATIO_1_1 -> "Best (1:1 Max)"
      }
    }
    val autoOpt = PhotoResolutionOption(
      key = "AUTO",
      width = bestOpt?.width ?: 0,
      height = bestOpt?.height ?: 0,
      label = autoLabel,
      detail = aspectRatio.label,
    )
    return listOf(autoOpt) + curated
  }

  private fun aspectTag(w: Int, h: Int): String {
    if (h <= 0) return ""
    val r = w.toFloat() / h.toFloat()
    return when {
      abs(r - 16f / 9f) < 0.08f -> "16:9"
      abs(r - 4f / 3f) < 0.08f -> "4:3"
      abs(r - 1f) < 0.06f -> "1:1"
      abs(r - 20f / 9f) < 0.10f -> "20:9"
      abs(r - 18f / 9f) < 0.08f -> "18:9"
      else -> String.format(Locale.US, "%.2f:1", r)
    }
  }

  private fun representativeVideoSize(quality: VideoQualityOption): Size = when (quality) {
    VideoQualityOption.UHD -> Size(3840, 2160)
    VideoQualityOption.FHD -> Size(1920, 1080)
    VideoQualityOption.HD -> Size(1280, 720)
    VideoQualityOption.SD -> Size(720, 480)
  }

  @OptIn(ExperimentalCamera2Interop::class)
  private fun findCameraCharacteristics(
    context: Context,
    isFront: Boolean,
  ): CameraCharacteristics? = runCatching {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val desiredFacing = if (isFront) {
      CameraCharacteristics.LENS_FACING_FRONT
    } else {
      CameraCharacteristics.LENS_FACING_BACK
    }
    // Prefer CameraX's primary logical camera ID (e.g. main 13MP/50MP sensor, not auxiliary 2MP depth/macro).
    val cameraXId = runCatching {
      val provider = ProcessCameraProvider.getInstance(context).get()
      val selector = if (isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
      val info = provider.availableCameraInfos.firstOrNull {
        runCatching { selector.filter(listOf(it)).isNotEmpty() }.getOrDefault(false)
      }
      info?.let { Camera2CameraInfo.from(it).cameraId }
    }.getOrNull()

    if (cameraXId != null) {
      return cm.getCameraCharacteristics(cameraXId)
    }

    // Fallback: pick matching facing lens with the largest sensor pixel array.
    val bestId = cm.cameraIdList
      .filter { camId ->
        cm.getCameraCharacteristics(camId).get(CameraCharacteristics.LENS_FACING) == desiredFacing
      }
      .maxByOrNull { camId ->
        val sz = cm.getCameraCharacteristics(camId).get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        (sz?.width?.toLong() ?: 0L) * (sz?.height?.toLong() ?: 0L)
      } ?: return null
    cm.getCameraCharacteristics(bestId)
  }.getOrNull()

  fun resolveTargetFpsRange(
    context: Context,
    isFront: Boolean,
    desiredFps: Int,
  ): Range<Int>? {
    if (desiredFps <= 0) return null
    val chars = findCameraCharacteristics(context, isFront) ?: return null
    val ranges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) ?: return null
    // Prefer exact fixed FPS range [fps, fps], then bounded range [*, fps], then range spanning fps.
    return ranges.firstOrNull { it.lower == desiredFps && it.upper == desiredFps }
      ?: ranges.filter { it.upper == desiredFps }.maxByOrNull { it.lower }
      ?: ranges.filter { it.lower <= desiredFps && it.upper >= desiredFps }.maxByOrNull { it.lower }
  }

  suspend fun queryDeviceCameraSpecs(
    context: Context,
    isFront: Boolean,
  ): DeviceCameraSpecs = withContext(Dispatchers.Default) {
    val chars = findCameraCharacteristics(context, isFront)
    val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    val aeRanges = chars?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty().toList()

    val autoOption = PhotoResolutionOption(
      key = "AUTO",
      width = 0,
      height = 0,
      label = "Auto (Recommended)",
      detail = "Balanced 16:9",
    )

    // Combine standard burst JPEG sizes AND high-resolution JPEG sizes (e.g. 13MP 4208x3120 / 48MP / 50MP).
    val standardSizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty().toList()
    val highResSizes = map?.getHighResolutionOutputSizes(ImageFormat.JPEG).orEmpty().toList()
    val jpegSizes = (standardSizes + highResSizes)
      .filter { it.width >= 640 && it.height >= 480 }
      .distinctBy { "${it.width}x${it.height}" }
      .sortedByDescending { it.width.toLong() * it.height.toLong() }

    val photoOptions = listOf(autoOption) + jpegSizes.map { sz ->
      val mp = (sz.width.toDouble() * sz.height.toDouble()) / 1_000_000.0
      val mpText = if (mp >= 10.0) {
        String.format(Locale.US, "%.0f MP", mp)
      } else {
        String.format(Locale.US, "%.1f MP", mp)
      }
      val aspect = aspectTag(sz.width, sz.height)
      PhotoResolutionOption(
        key = "${sz.width}x${sz.height}",
        width = sz.width,
        height = sz.height,
        label = "$mpText (${sz.width}×${sz.height})",
        detail = aspect,
      )
    }

    val supportedQualities = runCatching {
      val provider = ProcessCameraProvider.getInstance(context).get()
      val selector = if (isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
      val info = provider.availableCameraInfos.firstOrNull {
        runCatching { selector.filter(listOf(it)).isNotEmpty() }.getOrDefault(false)
      }
      if (info != null) {
        val caps = Recorder.getVideoCapabilities(info)
        val raw = caps.getSupportedQualities(DynamicRange.SDR)
        val ordered = mutableListOf<VideoQualityOption>()
        if (Quality.UHD in raw) ordered += VideoQualityOption.UHD
        if (Quality.FHD in raw) ordered += VideoQualityOption.FHD
        if (Quality.HD in raw) ordered += VideoQualityOption.HD
        if (Quality.SD in raw) ordered += VideoQualityOption.SD
        ordered
      } else emptyList()
    }.getOrDefault(emptyList()).ifEmpty {
      val videoSizes = map?.getOutputSizes(MediaRecorder::class.java).orEmpty()
      buildList {
        if (videoSizes.any { it.width >= 3840 && it.height >= 2160 }) add(VideoQualityOption.UHD)
        if (videoSizes.any { it.width >= 1920 && it.height >= 1080 }) add(VideoQualityOption.FHD)
        if (videoSizes.any { it.width >= 1280 && it.height >= 720 }) add(VideoQualityOption.HD)
        if (videoSizes.any { it.width >= 640 && it.height >= 480 } || isEmpty()) add(VideoQualityOption.SD)
      }
    }

    val candidateFps = listOf(24, 25, 30, 48, 50, 60, 120)
    val highSpeedMaxFpsBySize = mutableMapOf<String, Int>()
    runCatching {
      map?.highSpeedVideoSizes?.forEach { sz ->
        val maxHs = map.getHighSpeedVideoFpsRangesFor(sz)?.maxOfOrNull { it.upper } ?: 0
        if (maxHs > 0) highSpeedMaxFpsBySize["${sz.width}x${sz.height}"] = maxHs
      }
    }

    val fpsByQuality = mutableMapOf<VideoQualityOption, List<Int>>()
    val recorderSizes = map?.getOutputSizes(MediaRecorder::class.java).orEmpty()

    for (q in supportedQualities) {
      val rep = representativeVideoSize(q)
      val matchedSize = recorderSizes.firstOrNull { it.width == rep.width && it.height == rep.height }
        ?: recorderSizes.minByOrNull { abs(it.width - rep.width) + abs(it.height - rep.height) }

      val minFrameDurationNs = if (map != null && matchedSize != null) {
        runCatching { map.getOutputMinFrameDuration(MediaRecorder::class.java, matchedSize) }.getOrDefault(0L)
      } else 0L

      val durationCapFps = if (minFrameDurationNs > 0L) {
        (1_000_000_000.0 / minFrameDurationNs.toDouble()).roundToInt()
      } else 0

      val hsCapFps = matchedSize?.let { highSpeedMaxFpsBySize["${it.width}x${it.height}"] } ?: 0
      val maxAeFps = aeRanges.maxOfOrNull { it.upper } ?: 30

      val validFps = candidateFps.filter { fps ->
        val supportedByAe = when (fps) {
          24 -> aeRanges.any { (it.lower <= 24 && it.upper >= 24) }
          30 -> aeRanges.any { it.upper >= 30 }
          else -> aeRanges.any { it.upper == fps || (fps == 60 && it.upper >= 60) || (fps == 120 && it.upper >= 120) }
        }
        val withinStreamCap = when {
          durationCapFps > 0 -> fps <= maxOf(durationCapFps + 1, hsCapFps)
          else -> fps <= maxOf(maxAeFps, hsCapFps)
        }
        supportedByAe && withinStreamCap
      }.ifEmpty { listOf(30) }

      fpsByQuality[q] = listOf(0) + validFps
    }

    val topPhoto = jpegSizes.firstOrNull()
    val maxPhotoSummary = if (topPhoto != null) {
      val mp = (topPhoto.width.toDouble() * topPhoto.height.toDouble()) / 1_000_000.0
      String.format(Locale.US, "%.1f MP (%d×%d)", mp, topPhoto.width, topPhoto.height)
    } else "Default Camera Sensor"

    val maxVideoSummary = supportedQualities.firstOrNull()?.label ?: "FHD (1080p)"
    val globalMaxFps = fpsByQuality.values.flatten().filter { it > 0 }.maxOrNull() ?: 30
    val maxFpsSummary = "$globalMaxFps FPS Max"

    DeviceCameraSpecs(
      isFront = isFront,
      lensLabel = if (isFront) "Front Camera" else "Back Camera",
      photoResolutions = photoOptions,
      videoQualities = supportedQualities,
      fpsByVideoQuality = fpsByQuality,
      maxPhotoSummary = maxPhotoSummary,
      maxVideoSummary = maxVideoSummary,
      maxFpsSummary = maxFpsSummary,
    )
  }
}
