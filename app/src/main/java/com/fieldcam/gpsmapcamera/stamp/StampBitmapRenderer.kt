package com.fieldcam.gpsmapcamera.stamp

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.data.FileNameBuilder
import com.fieldcam.gpsmapcamera.model.AppSettings
import com.fieldcam.gpsmapcamera.model.CameraAspectRatio
import com.fieldcam.gpsmapcamera.model.CameraFilter
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.MapPosition
import com.fieldcam.gpsmapcamera.model.PhotoQuality
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SensorState
import com.fieldcam.gpsmapcamera.model.StampConfig
import com.fieldcam.gpsmapcamera.model.StampFont
import com.fieldcam.gpsmapcamera.model.StampPosition
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.model.WeatherState
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

object StampBitmapRenderer {

  fun generateQrBitmap(content: String, sizePx: Int = 256): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
      for (y in 0 until sizePx) {
        bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
      }
    }
    return bmp
  }

  fun createTextLogoBitmap(text: String, bgArgb: Int, textArgb: Int): Bitmap {
    val size = 180
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgArgb }
    canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 24f, 24f, bgPaint)
    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = textArgb
      textSize = 36f
      typeface = Typeface.DEFAULT_BOLD
      textAlign = Paint.Align.CENTER
    }
    val initials = text.trim().take(12).ifBlank { "LOGO" }
    val layout = StaticLayout.Builder.obtain(initials, 0, initials.length, tp, size - 20)
      .setAlignment(Layout.Alignment.ALIGN_CENTER)
      .build()
    canvas.save()
    canvas.translate(size / 2f, (size - layout.height) / 2f)
    layout.draw(canvas)
    canvas.restore()
    return bmp
  }

  fun filterColorMatrix(filter: CameraFilter, brightnessOffset: Float = 0f): ColorMatrix? {
    val base = when (filter) {
      CameraFilter.NORMAL -> null
      CameraFilter.BW -> ColorMatrix().apply { setSaturation(0f) }
      CameraFilter.SEPIA -> ColorMatrix().apply {
        setSaturation(0.2f)
        postConcat(ColorMatrix(floatArrayOf(
          1.15f, 0f, 0f, 0f, 15f,
          0f, 1.0f, 0f, 0f, 8f,
          0f, 0f, 0.8f, 0f, -10f,
          0f, 0f, 0f, 1f, 0f,
        )))
      }
      CameraFilter.VIVID -> ColorMatrix().apply { setSaturation(1.45f) }
      CameraFilter.COOL -> ColorMatrix(floatArrayOf(
        0.9f, 0f, 0f, 0f, 0f,
        0f, 1.0f, 0f, 0f, 5f,
        0f, 0f, 1.2f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f,
      ))
      CameraFilter.WARM -> ColorMatrix(floatArrayOf(
        1.15f, 0f, 0f, 0f, 12f,
        0f, 1.02f, 0f, 0f, 4f,
        0f, 0f, 0.85f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
      ))
      CameraFilter.VINTAGE -> ColorMatrix(floatArrayOf(
        0.95f, 0.05f, 0f, 0f, 10f,
        0f, 0.9f, 0.05f, 0f, 8f,
        0f, 0f, 0.78f, 0f, 15f,
        0f, 0f, 0f, 1f, 0f,
      ))
      CameraFilter.HIGH_CONTRAST -> ColorMatrix(floatArrayOf(
        1.35f, 0f, 0f, 0f, -35f,
        0f, 1.35f, 0f, 0f, -35f,
        0f, 0f, 1.35f, 0f, -35f,
        0f, 0f, 0f, 1f, 0f,
      ))
    }

    val b = (brightnessOffset.coerceIn(-0.5f, 0.5f)) * 200f
    if (kotlin.math.abs(b) < 0.5f) return base

    val brightMatrix = ColorMatrix(floatArrayOf(
      1f, 0f, 0f, 0f, b,
      0f, 1f, 0f, 0f, b,
      0f, 0f, 1f, 0f, b,
      0f, 0f, 0f, 1f, 0f,
    ))
    return if (base == null) brightMatrix else ColorMatrix(base).apply { postConcat(brightMatrix) }
  }

  private fun resolveTypeface(font: StampFont): Typeface = when (font) {
    StampFont.SANS_MEDIUM -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
    StampFont.MONOSPACE -> Typeface.MONOSPACE
    StampFont.SERIF -> Typeface.SERIF
    StampFont.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
  }

  fun renderStampBitmap(
    context: Context,
    targetWidth: Int,
    config: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
    mapThumb: Bitmap?,
    isFrontCamera: Boolean,
    timestampMs: Long = System.currentTimeMillis(),
    targetHeight: Int = (targetWidth * 4) / 3,
  ): Bitmap {
    // Normalize scale to the photo's short edge (1080p reference) so stamp size stays
    // identical across portrait/landscape and across phones with different sensor resolutions.
    val shortEdge = minOf(targetWidth, targetHeight).coerceAtLeast(360)
    val longEdge = maxOf(targetWidth, targetHeight).coerceAtLeast(360)
    // Gently soften scale on near-square (1:1) photos so the stamp card stays visually balanced.
    val aspectDamp = if (shortEdge * 1.15f >= longEdge) 0.88f else 1f
    val scale = (shortEdge / 1080f) * config.effectiveScaleFactor * aspectDamp
    val padFactor = config.stampPaddingPercent.coerceIn(30, 200) / 100f
    val lineFactor = config.stampLineSpacingPercent.coerceIn(50, 160) / 100f
    val marginFactor = config.stampMarginPercent.coerceIn(0, 150) / 100f
    val cornerFactor = config.stampCornerPercent.coerceIn(0, 200) / 100f
    val widthFactor = config.stampWidthPercent.coerceIn(50, 100) / 100f

    val padH = (22f * scale).toInt().coerceAtLeast(8)
    val padV = (20f * scale * padFactor).toInt().coerceAtLeast(4)
    val corner = 22f * scale * cornerFactor
    val typeface = resolveTypeface(config.font)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = config.textColorArgb.toInt()
      textSize = 34f * scale
      this.typeface = Typeface.create(typeface, Typeface.BOLD)
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = config.textColorArgb.toInt()
      textSize = 25f * scale
      this.typeface = typeface
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(
        220,
        Color.red(config.textColorArgb.toInt()),
        Color.green(config.textColorArgb.toInt()),
        Color.blue(config.textColorArgb.toInt()),
      )
      textSize = 22f * scale
      this.typeface = typeface
    }

    val lines = mutableListOf<Pair<String, TextPaint>>()
    val flag = if (config.showCountryFlag && resolvedLoc.countryCode.isNotBlank()) {
      CoordinateConverter.countryCodeToFlagEmoji(resolvedLoc.countryCode) + " "
    } else ""

    if (config.template == StampTemplateType.DATE_TIME) {
      val dtMain = SimpleDateFormat(
        if (config.use24Hour) "HH:mm" else "hh:mm a",
        Locale.getDefault()
      ).format(Date(timestampMs))
      val dayStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date(timestampMs))
      lines += dtMain to titlePaint
      lines += dayStr to bodyPaint
    }

    if (config.showShortAddress && resolvedLoc.shortAddress.isNotBlank()) {
      val manualTag = if (resolvedLoc.isManualInRange) " [Saved]" else ""
      lines += "$flag${resolvedLoc.shortAddress}$manualTag" to titlePaint
    }
    if (config.showFullAddress && resolvedLoc.fullAddress.isNotBlank()) {
      lines += resolvedLoc.fullAddress to bodyPaint
    }
    if (config.showLatLng) {
      lines += CoordinateConverter.formatCoordinates(
        resolvedLoc.latitude, resolvedLoc.longitude, config.coordinateFormat
      ) to subPaint
    }
    if (config.showPlusCode) {
      val pc = CoordinateConverter.encodePlusCode(resolvedLoc.latitude, resolvedLoc.longitude, config.fullPlusCode)
      lines += "Plus Code: $pc" to subPaint
    }
    if (config.showDateTime && config.template != StampTemplateType.DATE_TIME) {
      val dt = TelemetryFormatter.formatDateTime(config, timestampMs)
      val tz = if (config.showTimezone) " • ${TelemetryFormatter.formatTimezone()}" else ""
      lines += "$dt$tz" to subPaint
    } else if (config.showTimezone) {
      lines += TelemetryFormatter.formatTimezone() to subPaint
    }

    val chips = TelemetryFormatter.formatSummaryChips(config, live, weather, sensors)
    if (chips.isNotEmpty()) {
      lines += chips.joinToString("  •  ") to subPaint
    }
    if (config.showNote && config.noteText.isNotBlank()) {
      lines += "Note: ${config.noteText}" to subPaint
    }
    if (config.showPersonName && config.personName.isNotBlank()) {
      lines += "By: ${config.personName}" to subPaint
    }
    if (config.showContactNumber && config.contactNumber.isNotBlank()) {
      lines += "Tel: ${config.contactNumber}" to subPaint
    }
    if (config.showSequenceNumber) {
      lines += "Photo #${config.stampSequenceCounter}" to subPaint
    }
    if (config.showCameraIndicator) {
      lines += (if (isFrontCamera) "📷 Front Camera" else "📷 Rear Camera") to subPaint
    }

    val showSideVisual = config.showMap || config.template == StampTemplateType.QR_CODE || config.template == StampTemplateType.NAVIGATION_COMPASS
    val sideSize = if (showSideVisual) (185f * scale * padFactor.coerceIn(0.65f, 1.3f)).toInt() else 0
    val margin = (20f * scale * marginFactor).toInt()
    val maxCardW = (targetWidth - margin * 2).coerceAtLeast(220)
    val cardWidth = (maxCardW * widthFactor).toInt().coerceAtLeast(220)
    val cardLeft = ((targetWidth - cardWidth) / 2f)
    val cardRight = cardLeft + cardWidth
    val textMaxWidth = (cardWidth - padH * 2 - if (sideSize > 0) sideSize + padH else 0).coerceAtLeast(140)

    val lineExtra = (2f * scale * lineFactor).coerceAtLeast(0f)
    val layouts = lines.map { (txt, paint) ->
      StaticLayout.Builder.obtain(txt, 0, txt.length, paint, textMaxWidth)
        .setLineSpacing(lineExtra, 1f)
        .build()
    }

    val headerExtra = if (config.template == StampTemplateType.REPORTING && config.showReportingTag && config.reportingTag.isNotBlank()) {
      (42f * scale).toInt()
    } else 0
    val watermarkExtra = if (config.showWatermark) (28f * scale).toInt() else 0
    val rowGap = (6f * scale * lineFactor).toInt()
    val textTotalHeight = layouts.sumOf { it.height + rowGap }
    val contentHeight = maxOf(textTotalHeight + headerExtra, sideSize)
    val cardHeight = contentHeight + padV * 2 + watermarkExtra

    val outBmp = Bitmap.createBitmap(targetWidth, cardHeight + margin * 2, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(outBmp)

    val cardRect = RectF(
      cardLeft,
      margin.toFloat(),
      cardRight,
      (margin + cardHeight).toFloat(),
    )

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.bgColorArgb.toInt() }
    canvas.drawRoundRect(cardRect, corner, corner, bgPaint)

    val mapOnRight = config.mapPosition == MapPosition.RIGHT
    val sideX = if (mapOnRight) cardRect.right - padH - sideSize else cardRect.left + padH
    val sideY = cardRect.top + padV

    if (sideSize > 0) {
      val sideRect = RectF(sideX, sideY, sideX + sideSize, sideY + sideSize)
      when (config.template) {
        StampTemplateType.QR_CODE -> {
          val qr = generateQrBitmap(TelemetryFormatter.buildQrPayload(resolvedLoc, timestampMs), sideSize)
          canvas.drawBitmap(qr, null, sideRect, null)
        }
        StampTemplateType.NAVIGATION_COMPASS -> {
          drawCompassDial(canvas, sideRect, sensors.azimuthDeg, config.accentColorArgb.toInt(), config.textColorArgb.toInt())
        }
        else -> {
          val thumb = mapThumb ?: MiniMapFetcher.drawFallbackMap(config.mapStyle)
          val clipPath = android.graphics.Path().apply {
            addRoundRect(sideRect, 14f * scale, 14f * scale, android.graphics.Path.Direction.CW)
          }
          canvas.save()
          canvas.clipPath(clipPath)
          canvas.drawBitmap(thumb, null, sideRect, null)
          canvas.restore()
        }
      }
    }

    var textStartX = if (sideSize > 0 && !mapOnRight) sideX + sideSize + padH else cardRect.left + padH
    var curY = cardRect.top + padV

    if (config.template == StampTemplateType.REPORTING && config.showReportingTag && config.reportingTag.isNotBlank()) {
      val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.reportingTagBgArgb.toInt() }
      val tagTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f * scale
        this.typeface = Typeface.create(typeface, Typeface.BOLD)
      }
      val tagW = tagTextPaint.measureText(config.reportingTag) + 26f * scale
      val tagRect = RectF(textStartX, curY, textStartX + tagW, curY + 34f * scale)
      canvas.drawRoundRect(tagRect, 10f * scale, 10f * scale, tagPaint)
      canvas.drawText(config.reportingTag, textStartX + 13f * scale, curY + 24f * scale, tagTextPaint)
      curY += 42f * scale
    }

    for (layout in layouts) {
      canvas.save()
      canvas.translate(textStartX, curY)
      layout.draw(canvas)
      canvas.restore()
      curY += layout.height + rowGap
    }

    if (config.showLogo) {
      val logoBmp = loadLogoBitmap(context, config)
      if (logoBmp != null) {
        val logoSz = 64f * scale
        val lx = cardRect.right - padH - logoSz
        val ly = cardRect.top + padV
        canvas.drawBitmap(logoBmp, null, RectF(lx, ly, lx + logoSz, ly + logoSz), null)
      }
    }

    if (config.showWatermark) {
      val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 220, 230, 240)
        textSize = 18f * scale
        this.typeface = typeface
        textAlign = Paint.Align.RIGHT
      }
      canvas.drawText("Captured by GPS Map Camera", cardRect.right - padH, cardRect.bottom - 10f * scale, wmPaint)
    }

    return outBmp
  }

  private fun loadLogoBitmap(context: Context, config: StampConfig): Bitmap? {
    if (config.logoPath.isNotBlank()) {
      runCatching {
        val uri = Uri.parse(config.logoPath)
        if (uri.scheme == "content" || uri.scheme == "file") {
          context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } else {
          BitmapFactory.decodeFile(config.logoPath)
        }
      }.getOrNull()?.let { return it }
    }
    if (config.textLogoTitle.isNotBlank()) {
      return createTextLogoBitmap(
        config.textLogoTitle,
        config.accentColorArgb.toInt(),
        Color.WHITE,
      )
    }
    return null
  }

  private fun drawCompassDial(
    canvas: Canvas,
    rect: RectF,
    azimuthDeg: Float,
    accentColor: Int,
    textColor: Int,
  ) {
    val cx = rect.centerX()
    val cy = rect.centerY()
    val r = rect.width() / 2f - 8f
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = accentColor
      style = Paint.Style.STROKE
      strokeWidth = 4f
    }
    canvas.drawCircle(cx, cy, r, ringPaint)

    val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(239, 68, 68)
      strokeWidth = 5f
    }
    val rad = Math.toRadians((azimuthDeg - 90f).toDouble())
    canvas.drawLine(
      cx,
      cy,
      cx + (r * 0.65f * cos(rad)).toFloat(),
      cy + (r * 0.65f * sin(rad)).toFloat(),
      needlePaint,
    )

    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = textColor
      textSize = r * 0.36f
      textAlign = Paint.Align.CENTER
      typeface = Typeface.DEFAULT_BOLD
    }
    canvas.drawText("${azimuthDeg.toInt()}°", cx, cy + r * 0.48f, tp)
  }

  suspend fun processAndSaveCapturedPhoto(
    context: Context,
    rawFile: File,
    settings: AppSettings,
    live: LiveLocationState,
    resolvedLoc: ResolvedStampLocation,
    weather: WeatherState,
    sensors: SensorState,
    isFrontCamera: Boolean,
    deviceStepDeg: Int = 0,
  ): Uri? = withContext(Dispatchers.IO) {
    val originalExif = runCatching { ExifInterface(rawFile.absolutePath) }.getOrNull()
    val exifRotDeg = when (originalExif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90f
      ExifInterface.ORIENTATION_ROTATE_180 -> 180f
      ExifInterface.ORIENTATION_ROTATE_270 -> 270f
      else -> 0f
    }

    val decoded = BitmapFactory.decodeFile(rawFile.absolutePath) ?: return@withContext null
    var oriented = transformBitmap(
      src = decoded,
      rotationDeg = exifRotDeg,
      mirrorHorizontal = isFrontCamera && settings.mirrorFrontCamera,
      filter = settings.activeFilter,
      brightnessOffset = settings.brightnessOffset,
    )
    if (oriented !== decoded) decoded.recycle()

    val savedUri = stampAndSaveOrientedBitmap(
      context = context,
      initialBitmap = oriented,
      settings = settings,
      live = live,
      resolvedLoc = resolvedLoc,
      weather = weather,
      sensors = sensors,
      isFrontCamera = isFrontCamera,
      deviceStepDeg = deviceStepDeg,
      originalExif = originalExif,
    )
    rawFile.delete()
    savedUri
  }

  suspend fun processAndSaveVideoSnapshot(
    context: Context,
    frameBitmap: Bitmap,
    settings: AppSettings,
    live: LiveLocationState,
    resolvedLoc: ResolvedStampLocation,
    weather: WeatherState,
    sensors: SensorState,
    isFrontCamera: Boolean,
    deviceStepDeg: Int = 0,
  ): Uri? = withContext(Dispatchers.IO) {
    val filtered = transformBitmap(
      src = frameBitmap,
      rotationDeg = 0f,
      mirrorHorizontal = false,
      filter = settings.activeFilter,
      brightnessOffset = settings.brightnessOffset,
    )
    val safeBmp = if (filtered === frameBitmap) {
      frameBitmap.copy(Bitmap.Config.ARGB_8888, false)
    } else {
      filtered
    }
    stampAndSaveOrientedBitmap(
      context = context,
      initialBitmap = safeBmp,
      settings = settings.copy(aspectRatio = CameraAspectRatio.RATIO_16_9),
      live = live,
      resolvedLoc = resolvedLoc,
      weather = weather,
      sensors = sensors,
      isFrontCamera = isFrontCamera,
      deviceStepDeg = deviceStepDeg,
      originalExif = null,
    )
  }

  private suspend fun stampAndSaveOrientedBitmap(
    context: Context,
    initialBitmap: Bitmap,
    settings: AppSettings,
    live: LiveLocationState,
    resolvedLoc: ResolvedStampLocation,
    weather: WeatherState,
    sensors: SensorState,
    isFrontCamera: Boolean,
    deviceStepDeg: Int,
    originalExif: ExifInterface?,
  ): Uri? {
    var oriented = initialBitmap

    // Guarantee physical landscape/upside-down alignment even if CameraX EXIF stayed portrait
    val wantsLandscape = deviceStepDeg == 90 || deviceStepDeg == 270
    val isCurrentlyPortrait = oriented.height > oriented.width
    if (wantsLandscape && isCurrentlyPortrait) {
      val fixAngle = if (deviceStepDeg == 270) -90f else 90f
      val m = Matrix().apply { postRotate(fixAngle) }
      val rotated = Bitmap.createBitmap(oriented, 0, 0, oriented.width, oriented.height, m, true)
      oriented.recycle()
      oriented = rotated
    } else if (deviceStepDeg == 0 && oriented.width > oriented.height) {
      // Portrait requested when sensor gave landscape
      val m = Matrix().apply { postRotate(90f) }
      val rotated = Bitmap.createBitmap(oriented, 0, 0, oriented.width, oriented.height, m, true)
      oriented.recycle()
      oriented = rotated
    }

    // Center-crop cleanly to requested CameraAspectRatio without stretching
    val targetRatio = when (settings.aspectRatio) {
      CameraAspectRatio.RATIO_1_1 -> 1f
      CameraAspectRatio.RATIO_16_9 -> if (oriented.width >= oriented.height) 16f / 9f else 9f / 16f
      CameraAspectRatio.RATIO_4_3 -> if (oriented.width >= oriented.height) 4f / 3f else 3f / 4f
    }
    val curRatio = oriented.width.toFloat() / oriented.height.toFloat().coerceAtLeast(1f)
    if (kotlin.math.abs(curRatio - targetRatio) > 0.02f) {
      val cropW: Int
      val cropH: Int
      if (curRatio > targetRatio) {
        cropH = oriented.height
        cropW = (cropH * targetRatio).toInt().coerceIn(1, oriented.width)
      } else {
        cropW = oriented.width
        cropH = (cropW / targetRatio).toInt().coerceIn(1, oriented.height)
      }
      val x = ((oriented.width - cropW) / 2).coerceAtLeast(0)
      val y = ((oriented.height - cropH) / 2).coerceAtLeast(0)
      val cropped = Bitmap.createBitmap(oriented, x, y, cropW, cropH)
      oriented.recycle()
      oriented = cropped
    }

    val baseName = FileNameBuilder.buildMediaFileName(
      settings.fileNameConfig,
      resolvedLoc,
      settings.stampConfig.noteText,
      settings.stampConfig.fullPlusCode,
    )

    if (settings.saveOriginalPhoto) {
      saveBitmapToMediaStore(
        context = context,
        bitmap = oriented,
        displayName = "${baseName}_ORIG.jpg",
        folderName = settings.activeFolderName,
        quality = settings.photoQuality,
        qualityPercent = settings.effectiveJpegQuality,
        resolvedLoc = resolvedLoc,
        altitude = live.altitudeMeters,
        originalExif = originalExif,
      )
    }

    val mapThumb = if (settings.stampConfig.showMap && settings.stampConfig.template !in setOf(StampTemplateType.QR_CODE, StampTemplateType.NAVIGATION_COMPASS)) {
      MiniMapFetcher.fetchMapThumbnail(
        resolvedLoc.latitude,
        resolvedLoc.longitude,
        settings.stampConfig.mapZoom,
        settings.stampConfig.mapStyle,
        context,
      )
    } else null

    val stampBmp = renderStampBitmap(
      context = context,
      targetWidth = oriented.width,
      config = settings.stampConfig,
      resolvedLoc = resolvedLoc,
      live = live,
      weather = weather,
      sensors = sensors,
      mapThumb = mapThumb,
      isFrontCamera = isFrontCamera,
      targetHeight = oriented.height,
    )

    val stamped = oriented.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(stamped)
    val topY = if (settings.stampConfig.position == StampPosition.TOP) 0f else (stamped.height - stampBmp.height).toFloat().coerceAtLeast(0f)
    canvas.drawBitmap(stampBmp, 0f, topY, null)
    stampBmp.recycle()
    oriented.recycle()

    val savedUri = saveBitmapToMediaStore(
      context = context,
      bitmap = stamped,
      displayName = "$baseName.jpg",
      folderName = settings.activeFolderName,
      quality = settings.photoQuality,
      qualityPercent = settings.effectiveJpegQuality,
      resolvedLoc = resolvedLoc,
      altitude = live.altitudeMeters,
      originalExif = originalExif,
    )
    stamped.recycle()
    return savedUri
  }

  private fun transformBitmap(
    src: Bitmap,
    rotationDeg: Float,
    mirrorHorizontal: Boolean,
    filter: CameraFilter,
    brightnessOffset: Float = 0f,
  ): Bitmap {
    val cm = filterColorMatrix(filter, brightnessOffset)
    if (rotationDeg == 0f && !mirrorHorizontal && cm == null) return src

    val matrix = Matrix().apply {
      if (rotationDeg != 0f) postRotate(rotationDeg)
      if (mirrorHorizontal) postScale(-1f, 1f)
    }
    val rotated = if (rotationDeg != 0f || mirrorHorizontal) {
      Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    } else src

    if (cm == null) return rotated

    val filtered = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(filtered)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      colorFilter = ColorMatrixColorFilter(cm)
    }
    canvas.drawBitmap(rotated, 0f, 0f, paint)
    if (rotated !== src) rotated.recycle()
    return filtered
  }

  private fun saveBitmapToMediaStore(
    context: Context,
    bitmap: Bitmap,
    displayName: String,
    folderName: String,
    quality: PhotoQuality,
    resolvedLoc: ResolvedStampLocation,
    altitude: Double,
    originalExif: ExifInterface?,
    timestampMs: Long = System.currentTimeMillis(),
    qualityPercent: Int = quality.jpegQuality,
  ): Uri? {
    val tempFile = File(context.cacheDir, "tmp_$displayName")
    FileOutputStream(tempFile).use { out ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, qualityPercent.coerceIn(50, 100), out)
    }

    runCatching {
      val targetExif = ExifInterface(tempFile.absolutePath)
      val copyTags = listOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_ISO_SPEED_RATINGS,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
      )
      for (tag in copyTags) {
        originalExif?.getAttribute(tag)?.let { targetExif.setAttribute(tag, it) }
      }
      val origModel = originalExif?.getAttribute(ExifInterface.TAG_MODEL) ?: Build.MODEL
      targetExif.setAttribute(ExifInterface.TAG_MODEL, "$origModel :: GPS Map Camera")
      targetExif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, resolvedLoc.fullAddress)

      val stampDate = Date(timestampMs)
      val nowExif = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(stampDate)
      targetExif.setAttribute(ExifInterface.TAG_DATETIME, nowExif)
      targetExif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, nowExif)
      targetExif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, nowExif)

      if (resolvedLoc.latitude != 0.0 || resolvedLoc.longitude != 0.0) {
        targetExif.setLatLong(resolvedLoc.latitude, resolvedLoc.longitude)
        targetExif.setAltitude(altitude)
      }
      val utcFmt = SimpleDateFormat("yyyy:MM:dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
      val utcTimeFmt = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
      targetExif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, utcFmt.format(stampDate))
      targetExif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, utcTimeFmt.format(stampDate))
      targetExif.saveAttributes()
    }

    val safeFolder = folderName.ifBlank { "GPS Map Camera" }
    val relPath = if (safeFolder == "GPS Map Camera") {
      "${Environment.DIRECTORY_PICTURES}/GPS Map Camera"
    } else {
      "${Environment.DIRECTORY_PICTURES}/GPS Map Camera/$safeFolder"
    }

    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
      put(MediaStore.Images.Media.RELATIVE_PATH, relPath)
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { dst ->
      tempFile.inputStream().use { src -> src.copyTo(dst) }
    }
    values.clear()
    values.put(MediaStore.Images.Media.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
    tempFile.delete()
    return uri
  }

  data class PickedPhotoMetadata(
    val width: Int,
    val height: Int,
    val exifLatLng: Pair<Double, Double>?,
    val exifTimestampMs: Long?,
  )

  suspend fun readPhotoMetadata(context: Context, uri: Uri): PickedPhotoMetadata? = withContext(Dispatchers.IO) {
    runCatching {
      val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
      val latLng = exif?.latLong?.let { it[0] to it[1] }
      val dtStr = exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
        ?: exif?.getAttribute(ExifInterface.TAG_DATETIME)
      val tsMs = dtStr?.let {
        runCatching {
          SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(it)?.time
        }.getOrNull()
      }
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
      val rotated = orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270
      val w = if (rotated) bounds.outHeight else bounds.outWidth
      val h = if (rotated) bounds.outWidth else bounds.outHeight
      PickedPhotoMetadata(w.coerceAtLeast(1), h.coerceAtLeast(1), latLng, tsMs)
    }.getOrNull()
  }

  private fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 0): Pair<Bitmap, ExifInterface?>? {
    val exif = runCatching {
      context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
    }.getOrNull()
    val exifRotDeg = when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90f
      ExifInterface.ORIENTATION_ROTATE_180 -> 180f
      ExifInterface.ORIENTATION_ROTATE_270 -> 270f
      else -> 0f
    }
    val opts = BitmapFactory.Options()
    if (maxDim > 0) {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      var sample = 1
      while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
      opts.inSampleSize = sample
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, opts)
    } ?: return null
    val oriented = transformBitmap(
      src = decoded,
      rotationDeg = exifRotDeg,
      mirrorHorizontal = false,
      filter = CameraFilter.NORMAL,
      brightnessOffset = 0f,
    )
    if (oriented !== decoded) decoded.recycle()
    return oriented to exif
  }

  suspend fun renderGalleryStampPreview(
    context: Context,
    sourceUri: Uri,
    config: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
  ): Bitmap? = withContext(Dispatchers.IO) {
    val (oriented, _) = decodeOrientedBitmap(context, sourceUri, maxDim = 960) ?: return@withContext null
    val mapThumb = if (config.showMap && config.template !in setOf(StampTemplateType.QR_CODE, StampTemplateType.NAVIGATION_COMPASS)) {
      MiniMapFetcher.fetchMapThumbnail(
        resolvedLoc.latitude,
        resolvedLoc.longitude,
        config.mapZoom,
        config.mapStyle,
        context,
      )
    } else null
    val stampBmp = renderStampBitmap(
      context = context,
      targetWidth = oriented.width,
      config = config,
      resolvedLoc = resolvedLoc,
      live = live,
      weather = weather,
      sensors = sensors,
      mapThumb = mapThumb,
      isFrontCamera = false,
      timestampMs = timestampMs,
      targetHeight = oriented.height,
    )
    val stamped = oriented.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(stamped)
    val topY = if (config.position == StampPosition.TOP) 0f else (stamped.height - stampBmp.height).toFloat().coerceAtLeast(0f)
    canvas.drawBitmap(stampBmp, 0f, topY, null)
    stampBmp.recycle()
    oriented.recycle()
    stamped
  }

  suspend fun stampExistingPhoto(
    context: Context,
    sourceUri: Uri,
    settings: AppSettings,
    stampConfig: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
  ): Uri? = withContext(Dispatchers.IO) {
    val (oriented, originalExif) = decodeOrientedBitmap(context, sourceUri, maxDim = 0) ?: return@withContext null
    val mapThumb = if (stampConfig.showMap && stampConfig.template !in setOf(StampTemplateType.QR_CODE, StampTemplateType.NAVIGATION_COMPASS)) {
      MiniMapFetcher.fetchMapThumbnail(
        resolvedLoc.latitude,
        resolvedLoc.longitude,
        stampConfig.mapZoom,
        stampConfig.mapStyle,
        context,
      )
    } else null

    val stampBmp = renderStampBitmap(
      context = context,
      targetWidth = oriented.width,
      config = stampConfig,
      resolvedLoc = resolvedLoc,
      live = live,
      weather = weather,
      sensors = sensors,
      mapThumb = mapThumb,
      isFrontCamera = false,
      timestampMs = timestampMs,
      targetHeight = oriented.height,
    )
    val stamped = oriented.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(stamped)
    val topY = if (stampConfig.position == StampPosition.TOP) 0f else (stamped.height - stampBmp.height).toFloat().coerceAtLeast(0f)
    canvas.drawBitmap(stampBmp, 0f, topY, null)
    stampBmp.recycle()
    oriented.recycle()

    val baseName = FileNameBuilder.buildMediaFileName(
      settings.fileNameConfig,
      resolvedLoc,
      stampConfig.noteText,
      stampConfig.fullPlusCode,
    ) + "_STAMP"

    val savedUri = saveBitmapToMediaStore(
      context = context,
      bitmap = stamped,
      displayName = "$baseName.jpg",
      folderName = settings.activeFolderName,
      quality = settings.photoQuality,
      qualityPercent = settings.effectiveJpegQuality,
      resolvedLoc = resolvedLoc,
      altitude = live.altitudeMeters,
      originalExif = originalExif,
      timestampMs = timestampMs,
    )
    stamped.recycle()
    savedUri
  }
}
