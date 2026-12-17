package com.fieldcam.gpsmapcamera.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.fieldcam.gpsmapcamera.model.MapStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

object MiniMapFetcher {
  private var cachedKey: String? = null
  private var cachedBitmap: Bitmap? = null

  suspend fun fetchMapThumbnail(
    lat: Double,
    lng: Double,
    zoom: Int,
    style: MapStyle,
    context: Context? = null,
  ): Bitmap = withContext(Dispatchers.IO) {
    if (lat == 0.0 && lng == 0.0) return@withContext drawFallbackMap(style, lat, lng)

    val z = zoom.coerceIn(3, 18)
    val n = 1 shl z
    val xFrac = (lng + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat)
    val yFrac = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    val xTile = floor(xFrac).toInt().coerceIn(0, n - 1)
    val yTile = floor(yFrac).toInt().coerceIn(0, n - 1)
    val pxInTile = ((xFrac - xTile) * 256).toFloat()
    val pyInTile = ((yFrac - yTile) * 256).toFloat()

    val key = "${style.name}_${z}_${xTile}_${yTile}"
    val cacheDir = context?.let { File(it.filesDir, "offline_map_tiles").apply { mkdirs() } }
    val diskFile = cacheDir?.let { File(it, "$key.png") }

    val baseTile = when {
      cachedKey == key && cachedBitmap != null -> cachedBitmap!!
      diskFile?.exists() == true -> {
        val loaded = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
        if (loaded != null) {
          cachedKey = key
          cachedBitmap = loaded
          loaded
        } else {
          drawFallbackMap(style, lat, lng)
        }
      }
      else -> {
        val downloaded = downloadTile(style, z, xTile, yTile)
        if (downloaded != null) {
          cachedKey = key
          cachedBitmap = downloaded
          if (diskFile != null) saveTileToDisk(diskFile, cacheDir, downloaded)
          downloaded
        } else {
          // Zero-network fallback: check nearby zoom tile on disk before synthetic grid fallback
          val altTile = findCachedTileForCoords(cacheDir, style, lat, lng, z)
          altTile ?: drawFallbackMap(style, lat, lng)
        }
      }
    }

    val out = baseTile.copy(Bitmap.Config.ARGB_8888, true)
    drawPin(out, pxInTile.coerceIn(28f, out.width - 28f), pyInTile.coerceIn(36f, out.height - 20f))
    out
  }

  private fun saveTileToDisk(file: File, dir: File, bmp: Bitmap) {
    runCatching {
      FileOutputStream(file).use { out ->
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
      }
      val all = dir.listFiles() ?: return
      if (all.size > 300) {
        all.sortedBy { it.lastModified() }.take(all.size - 250).forEach { it.delete() }
      }
    }
  }

  private fun findCachedTileForCoords(
    dir: File?,
    style: MapStyle,
    lat: Double,
    lng: Double,
    preferredZoom: Int,
  ): Bitmap? {
    if (dir == null || !dir.exists()) return null
    val latRad = Math.toRadians(lat)
    for (z in ((preferredZoom - 2)..(preferredZoom + 2)).reversed()) {
      if (z !in 3..18) continue
      val n = 1 shl z
      val xTile = floor((lng + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
      val yTile = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
      val candidate = File(dir, "${style.name}_${z}_${xTile}_${yTile}.png")
      if (candidate.exists()) {
        runCatching { BitmapFactory.decodeFile(candidate.absolutePath) }.getOrNull()?.let { return it }
      }
    }
    return null
  }

  private fun downloadTile(style: MapStyle, z: Int, x: Int, y: Int): Bitmap? {
    val tileUrl = when (style) {
      MapStyle.NORMAL -> "https://tile.openstreetmap.org/$z/$x/$y.png"
      MapStyle.SATELLITE, MapStyle.HYBRID ->
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
      MapStyle.TERRAIN -> "https://tile.opentopomap.org/$z/$x/$y.png"
    }
    return runCatching {
      val conn = (URL(tileUrl).openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", "FieldCamGPSMapCamera/1.0")
        connectTimeout = 5000
        readTimeout = 5000
      }
      if (conn.responseCode == 200) {
        conn.inputStream.use { BitmapFactory.decodeStream(it) }
      } else null
    }.getOrNull()
  }

  fun drawFallbackMap(style: MapStyle, lat: Double = 0.0, lng: Double = 0.0): Bitmap {
    val size = 256
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bg = when (style) {
      MapStyle.SATELLITE, MapStyle.HYBRID -> Color.rgb(24, 48, 38)
      MapStyle.TERRAIN -> Color.rgb(225, 232, 210)
      MapStyle.NORMAL -> Color.rgb(228, 236, 242)
    }
    canvas.drawColor(bg)
    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(60, 100, 120, 140)
      strokeWidth = 2f
    }
    for (i in 1..4) {
      val pos = size * i / 5f
      canvas.drawLine(pos, 0f, pos, size.toFloat(), gridPaint)
      canvas.drawLine(0f, pos, size.toFloat(), pos, gridPaint)
    }
    if (lat != 0.0 || lng != 0.0) {
      val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(175, 15, 23, 42)
        textSize = 18f
        textAlign = Paint.Align.CENTER
      }
      canvas.drawText(
        String.format(Locale.US, "%.4f, %.4f", lat, lng),
        size / 2f,
        size - 16f,
        labelPaint,
      )
    }
    drawPin(bmp, size / 2f, size / 2f)
    return bmp
  }

  private fun drawPin(bmp: Bitmap, cx: Float, cy: Float) {
    val canvas = Canvas(bmp)
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
    canvas.drawCircle(cx, cy + 4f, 10f, shadow)

    val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 68, 68) }
    val path = Path().apply {
      moveTo(cx, cy)
      cubicTo(cx - 22f, cy - 22f, cx - 22f, cy - 48f, cx, cy - 48f)
      cubicTo(cx + 22f, cy - 48f, cx + 22f, cy - 22f, cx, cy)
      close()
    }
    canvas.drawPath(path, pinPaint)
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    canvas.drawCircle(cx, cy - 32f, 7f, dotPaint)
  }
}
