package com.fieldcam.gpsmapcamera.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.fieldcam.gpsmapcamera.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class PdfReportConfig(
  val companyName: String = "",
  val projectName: String = "",
  val reportTitle: String = "Field Photo Report",
  val reportBy: String = "",
  val supervisor: String = "",
  val remark: String = "",
  val twoColumns: Boolean = false,
)

data class BeforeAfterPair(
  val title: String,
  val description: String,
  val before: MediaItem,
  val after: MediaItem,
)

data class BeforeAfterReportConfig(
  val companyName: String = "",
  val reportTitle: String = "Before / After Comparison Report",
  val preparedBy: String = "",
  val summary: String = "",
)

object ReportGenerators {

  private const val PAGE_W = 595
  private const val PAGE_H = 842
  private const val MARGIN = 32f

  private fun decodeScaledBitmap(context: Context, uriStr: String, maxDim: Int = 900): Bitmap? {
    return runCatching {
      val uri = Uri.parse(uriStr)
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
      var sample = 1
      while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
      val loadOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, loadOpts) }
    }.getOrNull()
  }

  private fun shareUriForFile(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  suspend fun generatePhotoPdf(
    context: Context,
    photos: List<MediaItem>,
    config: PdfReportConfig,
  ): Uri? = withContext(Dispatchers.IO) {
    if (photos.isEmpty()) return@withContext null
    val limited = photos.take(25)
    val doc = PdfDocument()
    var pageNum = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
    var canvas = page.canvas

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      textSize = 18f
      typeface = Typeface.DEFAULT_BOLD
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(71, 85, 105)
      textSize = 10.5f
    }
    val linkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(2, 132, 199)
      textSize = 9.5f
    }
    val linePaint = Paint().apply {
      color = Color.rgb(226, 232, 240)
      strokeWidth = 1f
    }

    var curY = MARGIN
    // Header
    canvas.drawText(config.reportTitle.ifBlank { "Field Photo Report" }, MARGIN, curY + 18f, titlePaint)
    curY += 26f
    val metaLines = listOfNotNull(
      config.companyName.takeIf { it.isNotBlank() }?.let { "Company: $it" },
      config.projectName.takeIf { it.isNotBlank() }?.let { "Project: $it" },
      config.reportBy.takeIf { it.isNotBlank() }?.let { "Report By: $it" },
      config.supervisor.takeIf { it.isNotBlank() }?.let { "Supervisor: $it" },
      config.remark.takeIf { it.isNotBlank() }?.let { "Remark: $it" },
      "Generated: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())}",
    )
    for (ml in metaLines) {
      canvas.drawText(ml, MARGIN, curY + 11f, subPaint)
      curY += 15f
    }
    curY += 8f
    canvas.drawLine(MARGIN, curY, PAGE_W - MARGIN, curY, linePaint)
    curY += 14f

    val contentW = PAGE_W - MARGIN * 2
    if (!config.twoColumns) {
      for (item in limited) {
        val blockH = 270f
        if (curY + blockH > PAGE_H - MARGIN) {
          doc.finishPage(page)
          pageNum++
          page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
          canvas = page.canvas
          curY = MARGIN
        }
        val bmp = decodeScaledBitmap(context, item.uriString, 800)
        if (bmp != null) {
          val imgRect = fitRect(bmp.width, bmp.height, MARGIN, curY, contentW, 200f)
          canvas.drawBitmap(bmp, null, imgRect, null)
          bmp.recycle()
        }
        var ty = curY + 208f
        canvas.drawText(item.displayName, MARGIN, ty + 10f, subPaint)
        ty += 14f
        if (item.addressHint.isNotBlank()) {
          val layout = StaticLayout.Builder.obtain(item.addressHint, 0, item.addressHint.length, subPaint, contentW.toInt()).build()
          canvas.save()
          canvas.translate(MARGIN, ty)
          layout.draw(canvas)
          canvas.restore()
          ty += layout.height + 4f
        }
        if (item.latitude != null && item.longitude != null) {
          canvas.drawText("https://maps.google.com/?q=${item.latitude},${item.longitude}", MARGIN, ty + 10f, linkPaint)
        }
        curY += blockH
      }
    } else {
      val colW = (contentW - 16f) / 2f
      for (row in limited.chunked(2)) {
        val rowH = 225f
        if (curY + rowH > PAGE_H - MARGIN) {
          doc.finishPage(page)
          pageNum++
          page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
          canvas = page.canvas
          curY = MARGIN
        }
        row.forEachIndexed { idx, item ->
          val x = MARGIN + idx * (colW + 16f)
          val bmp = decodeScaledBitmap(context, item.uriString, 600)
          if (bmp != null) {
            val imgRect = fitRect(bmp.width, bmp.height, x, curY, colW, 155f)
            canvas.drawBitmap(bmp, null, imgRect, null)
            bmp.recycle()
          }
          canvas.drawText(item.displayName.take(30), x, curY + 170f, subPaint)
          if (item.latitude != null && item.longitude != null) {
            canvas.drawText(
              String.format(Locale.US, "%.5f, %.5f", item.latitude, item.longitude),
              x,
              curY + 184f,
              linkPaint,
            )
          }
        }
        curY += rowH
      }
    }

    doc.finishPage(page)
    val dir = File(context.filesDir, "reports").apply { mkdirs() }
    val outFile = File(dir, "PhotoReport_${System.currentTimeMillis()}.pdf")
    FileOutputStream(outFile).use { doc.writeTo(it) }
    doc.close()
    shareUriForFile(context, outFile)
  }

  suspend fun generateBeforeAfterPdf(
    context: Context,
    pairs: List<BeforeAfterPair>,
    config: BeforeAfterReportConfig,
  ): Uri? = withContext(Dispatchers.IO) {
    if (pairs.isEmpty()) return@withContext null
    val doc = PdfDocument()
    var pageNum = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
    var canvas = page.canvas

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      textSize = 18f
      typeface = Typeface.DEFAULT_BOLD
    }
    val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(30, 41, 59)
      textSize = 12f
      typeface = Typeface.DEFAULT_BOLD
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(71, 85, 105)
      textSize = 10f
    }

    var curY = MARGIN
    canvas.drawText(config.reportTitle.ifBlank { "Before / After Comparison" }, MARGIN, curY + 18f, titlePaint)
    curY += 26f
    listOfNotNull(
      config.companyName.takeIf { it.isNotBlank() }?.let { "Company: $it" },
      config.preparedBy.takeIf { it.isNotBlank() }?.let { "Prepared By: $it" },
      config.summary.takeIf { it.isNotBlank() }?.let { "Summary: $it" },
    ).forEach {
      canvas.drawText(it, MARGIN, curY + 11f, subPaint)
      curY += 15f
    }
    curY += 12f

    val colW = (PAGE_W - MARGIN * 2 - 14f) / 2f
    for (pair in pairs) {
      val blockH = 240f
      if (curY + blockH > PAGE_H - MARGIN) {
        doc.finishPage(page)
        pageNum++
        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        canvas = page.canvas
        curY = MARGIN
      }
      canvas.drawText(pair.title.ifBlank { "Comparison" }, MARGIN, curY + 12f, labelPaint)
      curY += 18f
      if (pair.description.isNotBlank()) {
        canvas.drawText(pair.description, MARGIN, curY + 10f, subPaint)
        curY += 14f
      }
      canvas.drawText("BEFORE", MARGIN, curY + 10f, labelPaint)
      canvas.drawText("AFTER", MARGIN + colW + 14f, curY + 10f, labelPaint)
      curY += 14f

      decodeScaledBitmap(context, pair.before.uriString, 600)?.let { bmp ->
        canvas.drawBitmap(bmp, null, fitRect(bmp.width, bmp.height, MARGIN, curY, colW, 165f), null)
        bmp.recycle()
      }
      decodeScaledBitmap(context, pair.after.uriString, 600)?.let { bmp ->
        canvas.drawBitmap(bmp, null, fitRect(bmp.width, bmp.height, MARGIN + colW + 14f, curY, colW, 165f), null)
        bmp.recycle()
      }
      curY += 185f
    }

    doc.finishPage(page)
    val dir = File(context.filesDir, "reports").apply { mkdirs() }
    val outFile = File(dir, "BeforeAfter_${System.currentTimeMillis()}.pdf")
    FileOutputStream(outFile).use { doc.writeTo(it) }
    doc.close()
    shareUriForFile(context, outFile)
  }

  suspend fun exportKmlOrKmz(
    context: Context,
    photos: List<MediaItem>,
    title: String,
    asKmz: Boolean,
    includeRouteLine: Boolean,
    includeAddressAndTime: Boolean,
  ): Uri? = withContext(Dispatchers.IO) {
    val geotagged = photos.filter { it.latitude != null && it.longitude != null }.take(100)
    if (geotagged.isEmpty()) return@withContext null

    val dir = File(context.filesDir, "reports").apply { mkdirs() }
    val safeName = title.ifBlank { "GPS_Map_Camera_Report" }.replace(Regex("[^A-Za-z0-9_-]"), "_")

    if (!asKmz) {
      val kml = buildKmlString(context, geotagged, title, false, includeRouteLine, includeAddressAndTime)
      val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.kml")
      outFile.writeText(kml, Charsets.UTF_8)
      return@withContext shareUriForFile(context, outFile)
    }

    val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.kmz")
    ZipOutputStream(FileOutputStream(outFile)).use { zip ->
      geotagged.forEachIndexed { idx, item ->
        val bmp = decodeScaledBitmap(context, item.uriString, 1024)
        if (bmp != null) {
          zip.putNextEntry(ZipEntry("files/photo_${idx + 1}.jpg"))
          val baos = ByteArrayOutputStream()
          bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
          zip.write(baos.toByteArray())
          zip.closeEntry()

          val pin = createCircularPinBitmap(bmp)
          zip.putNextEntry(ZipEntry("files/pin_${idx + 1}.png"))
          val pBaos = ByteArrayOutputStream()
          pin.compress(Bitmap.CompressFormat.PNG, 100, pBaos)
          zip.write(pBaos.toByteArray())
          zip.closeEntry()
          pin.recycle()
          bmp.recycle()
        }
      }
      val kml = buildKmlString(context, geotagged, title, true, includeRouteLine, includeAddressAndTime)
      zip.putNextEntry(ZipEntry("doc.kml"))
      zip.write(kml.toByteArray(Charsets.UTF_8))
      zip.closeEntry()
    }
    shareUriForFile(context, outFile)
  }

  private fun buildKmlString(
    context: Context,
    items: List<MediaItem>,
    title: String,
    isKmz: Boolean,
    includeRouteLine: Boolean,
    includeAddressAndTime: Boolean,
  ): String {
    val sb = StringBuilder()
    sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
    sb.append("  <name>${escapeXml(title.ifBlank { "GPS Map Camera Report" })}</name>\n")
    sb.append("  <open>1</open>\n")
    if (includeRouteLine && items.size >= 2) {
      sb.append("  <Style id=\"routePath\"><LineStyle><color>ff00b4ff</color><width>4</width></LineStyle></Style>\n")
    }
    items.forEachIndexed { idx, _ ->
      val iconHref = if (isKmz) "files/pin_${idx + 1}.png" else "http://maps.google.com/mapfiles/kml/pushpin/red-pushpin.png"
      sb.append("  <Style id=\"pin_${idx + 1}\"><IconStyle><scale>1.2</scale><Icon><href>$iconHref</href></Icon></IconStyle></Style>\n")
    }

    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    items.forEachIndexed { idx, item ->
      val lat = item.latitude ?: return@forEachIndexed
      val lng = item.longitude ?: return@forEachIndexed
      sb.append("  <Placemark>\n")
      sb.append("    <name>${escapeXml(item.displayName)}</name>\n")
      sb.append("    <styleUrl>#pin_${idx + 1}</styleUrl>\n")
      val desc = buildString {
        if (isKmz) append("<img src=\"files/photo_${idx + 1}.jpg\" width=\"360\"/><br/>")
        if (includeAddressAndTime) {
          if (item.addressHint.isNotBlank()) append("<b>Address:</b> ${escapeXml(item.addressHint)}<br/>")
          append("<b>Captured:</b> ${fmt.format(Date(item.dateAddedSec * 1000L))}<br/>")
        }
        append("<b>Coords:</b> $lat, $lng")
      }
      sb.append("    <description><![CDATA[$desc]]></description>\n")
      sb.append("    <Point><coordinates>$lng,$lat,0</coordinates></Point>\n")
      sb.append("  </Placemark>\n")
    }

    if (includeRouteLine && items.size >= 2) {
      sb.append("  <Placemark><name>Survey Route</name><styleUrl>#routePath</styleUrl><LineString><tessellate>1</tessellate><coordinates>\n")
      for (item in items) {
        sb.append("      ${item.longitude},${item.latitude},0\n")
      }
      sb.append("  </coordinates></LineString></Placemark>\n")
    }
    sb.append("</Document>\n</kml>\n")
    return sb.toString()
  }

  private fun createCircularPinBitmap(src: Bitmap): Bitmap {
    val sz = 96
    val out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    c.drawCircle(sz / 2f, sz / 2f, sz / 2f - 2f, border)
    val path = Path().apply { addCircle(sz / 2f, sz / 2f, sz / 2f - 6f, Path.Direction.CW) }
    c.save()
    c.clipPath(path)
    c.drawBitmap(src, null, RectF(6f, 6f, sz - 6f, sz - 6f), null)
    c.restore()
    return out
  }

  private fun fitRect(bw: Int, bh: Int, x: Float, y: Float, maxW: Float, maxH: Float): RectF {
    val ratio = minOf(maxW / bw, maxH / bh)
    val w = bw * ratio
    val h = bh * ratio
    val left = x + (maxW - w) / 2f
    val top = y + (maxH - h) / 2f
    return RectF(left, top, left + w, top + h)
  }

  private fun escapeXml(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
