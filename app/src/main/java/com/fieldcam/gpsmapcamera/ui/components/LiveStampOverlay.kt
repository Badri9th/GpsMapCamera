package com.fieldcam.gpsmapcamera.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.MapPosition
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SensorState
import com.fieldcam.gpsmapcamera.model.StampConfig
import com.fieldcam.gpsmapcamera.model.StampFont
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.model.WeatherState
import com.fieldcam.gpsmapcamera.stamp.StampBitmapRenderer
import com.fieldcam.gpsmapcamera.stamp.TelemetryFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveStampOverlay(
  config: StampConfig,
  resolvedLoc: ResolvedStampLocation,
  live: LiveLocationState,
  weather: WeatherState,
  sensors: SensorState,
  mapBitmap: Bitmap?,
  isFrontCamera: Boolean,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  val bgColor = Color(config.bgColorArgb.toInt())
  val textColor = Color(config.textColorArgb.toInt())
  val accentColor = Color(config.accentColorArgb.toInt())
  val fontFamily = when (config.font) {
    StampFont.MONOSPACE -> FontFamily.Monospace
    StampFont.SERIF -> FontFamily.Serif
    else -> FontFamily.SansSerif
  }
  val densityFontScale = LocalDensity.current.fontScale.coerceAtLeast(0.5f)
  val padFactor = config.stampPaddingPercent.coerceIn(30, 200) / 100f
  val lineFactor = config.stampLineSpacingPercent.coerceIn(50, 160) / 100f
  val cornerFactor = config.stampCornerPercent.coerceIn(0, 200) / 100f
  val marginFactor = config.stampMarginPercent.coerceIn(0, 150) / 100f
  val widthFrac = config.stampWidthPercent.coerceIn(50, 100) / 100f

  val qrBitmap = remember(
    config.template,
    resolvedLoc.latitude,
    resolvedLoc.longitude,
    resolvedLoc.fullAddress,
  ) {
    if (config.template == StampTemplateType.QR_CODE) {
      StampBitmapRenderer.generateQrBitmap(
        TelemetryFormatter.buildQrPayload(resolvedLoc, System.currentTimeMillis()),
        180,
      )
    } else null
  }

  val flag = if (config.showCountryFlag && resolvedLoc.countryCode.isNotBlank()) {
    CoordinateConverter.countryCodeToFlagEmoji(resolvedLoc.countryCode) + " "
  } else ""

  val chips = TelemetryFormatter.formatSummaryChips(config, live, weather, sensors)

  val screenCfg = LocalConfiguration.current
  val shortScreenDp = minOf(screenCfg.screenWidthDp, screenCfg.screenHeightDp).toFloat().coerceAtLeast(320f)
  // Normalize relative to a 360dp phone short-edge width and neutralize system fontScale so the
  // stamp keeps consistent visual proportions across devices (e.g. realme C25s vs OnePlus 13R).
  val widthNorm = (shortScreenDp / 360f).coerceIn(0.85f, 1.30f)
  val scale = config.effectiveScaleFactor * widthNorm
  fun stampSp(base: Float): TextUnit = ((base * scale) / densityFontScale).sp

  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    val sideDp = (74f * scale * padFactor.coerceIn(0.65f, 1.3f)).dp
    val sideContent: (@Composable () -> Unit)? = when {
      config.template == StampTemplateType.QR_CODE && qrBitmap != null -> {
        {
          Image(
            bitmap = qrBitmap.asImageBitmap(),
            contentDescription = "Location QR",
            modifier = Modifier
              .size(sideDp)
              .clip(RoundedCornerShape((8f * cornerFactor).dp))
              .background(Color.White),
          )
        }
      }
      config.template == StampTemplateType.NAVIGATION_COMPASS -> {
        {
          Box(
            modifier = Modifier
              .size(sideDp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = sensors.compassCardinal,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                fontSize = stampSp(16f),
                fontFamily = fontFamily,
              )
              Text(
                text = "${sensors.azimuthDeg.toInt()}°",
                color = textColor,
                fontSize = stampSp(11f),
                fontFamily = fontFamily,
              )
            }
          }
        }
      }
      config.showMap -> {
        {
          if (mapBitmap != null) {
            Image(
              bitmap = mapBitmap.asImageBitmap(),
              contentDescription = "Mini map",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(sideDp)
                .clip(RoundedCornerShape((10f * cornerFactor).dp)),
            )
          } else {
            Box(
              modifier = Modifier
                .size(sideDp)
                .clip(RoundedCornerShape((10f * cornerFactor).dp))
                .background(Color(0xFF1E293B)),
              contentAlignment = Alignment.Center,
            ) {
              Text("MAP", color = accentColor, fontSize = stampSp(10f), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
      else -> null
    }

    Box(
      modifier = Modifier
        .fillMaxWidth(widthFrac)
        .padding(
          horizontal = (10f * scale * marginFactor).dp,
          vertical = (6f * scale * marginFactor).dp,
        )
        .clip(RoundedCornerShape((14f * scale * cornerFactor).dp))
        .background(bgColor)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(
          horizontal = (10f * scale).dp,
          vertical = (9f * scale * padFactor).dp,
        ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((9f * scale).dp),
      ) {
        if (sideContent != null && config.mapPosition == MapPosition.LEFT) {
          sideContent()
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy((2f * scale * lineFactor).dp),
        ) {
          if (config.template == StampTemplateType.REPORTING && config.showReportingTag && config.reportingTag.isNotBlank()) {
            Text(
              text = config.reportingTag,
              color = Color.White,
              fontSize = stampSp(9.5f),
              fontWeight = FontWeight.Bold,
              fontFamily = fontFamily,
              modifier = Modifier
                .clip(RoundedCornerShape((6f * scale).dp))
                .background(Color(config.reportingTagBgArgb.toInt()))
                .padding(horizontal = (8f * scale).dp, vertical = (2f * scale * padFactor.coerceIn(0.6f, 1.4f)).dp),
            )
          }

          if (config.template == StampTemplateType.DATE_TIME) {
            val dtMain = SimpleDateFormat(
              if (config.use24Hour) "HH:mm" else "hh:mm a",
              Locale.getDefault(),
            ).format(Date())
            val dayStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
            Text(
              text = "$dtMain • $dayStr",
              color = accentColor,
              fontWeight = FontWeight.Bold,
              fontSize = stampSp(12.5f),
              fontFamily = fontFamily,
            )
          }

          if (config.showShortAddress && resolvedLoc.shortAddress.isNotBlank()) {
            val manualTag = if (resolvedLoc.isManualInRange) " (Saved)" else ""
            Text(
              text = "$flag${resolvedLoc.shortAddress}$manualTag",
              color = textColor,
              fontWeight = FontWeight.Bold,
              fontSize = stampSp(12.5f),
              fontFamily = fontFamily,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (config.showFullAddress && resolvedLoc.fullAddress.isNotBlank()) {
            Text(
              text = resolvedLoc.fullAddress,
              color = textColor.copy(alpha = 0.92f),
              fontSize = stampSp(10f),
              lineHeight = stampSp(12.5f * lineFactor.coerceIn(0.75f, 1.4f)),
              fontFamily = fontFamily,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (config.showLatLng) {
            Text(
              text = CoordinateConverter.formatCoordinates(
                resolvedLoc.latitude, resolvedLoc.longitude, config.coordinateFormat
              ),
              color = textColor.copy(alpha = 0.88f),
              fontSize = stampSp(9.5f),
              fontFamily = fontFamily,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (config.showPlusCode && resolvedLoc.latitude != 0.0) {
            Text(
              text = "Plus Code: ${CoordinateConverter.encodePlusCode(resolvedLoc.latitude, resolvedLoc.longitude, config.fullPlusCode)}",
              color = textColor.copy(alpha = 0.85f),
              fontSize = stampSp(9f),
              fontFamily = fontFamily,
            )
          }

          if (config.showDateTime && config.template != StampTemplateType.DATE_TIME) {
            val tz = if (config.showTimezone) " • ${TelemetryFormatter.formatTimezone()}" else ""
            Text(
              text = "${TelemetryFormatter.formatDateTime(config)}$tz",
              color = textColor.copy(alpha = 0.85f),
              fontSize = stampSp(9f),
              fontFamily = fontFamily,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (chips.isNotEmpty()) {
            Text(
              text = chips.joinToString("  •  "),
              color = accentColor,
              fontSize = stampSp(9f),
              lineHeight = stampSp(11.5f * lineFactor.coerceIn(0.75f, 1.4f)),
              fontFamily = fontFamily,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (config.showNote && config.noteText.isNotBlank()) {
            Text(
              text = "Note: ${config.noteText}",
              color = textColor,
              fontSize = stampSp(9f),
              fontFamily = fontFamily,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val extras = buildList {
            if (config.showPersonName && config.personName.isNotBlank()) add("By: ${config.personName}")
            if (config.showContactNumber && config.contactNumber.isNotBlank()) add("Tel: ${config.contactNumber}")
            if (config.showSequenceNumber) add("#${config.stampSequenceCounter}")
            if (config.showCameraIndicator) add(if (isFrontCamera) "Front" else "Rear")
          }
          if (extras.isNotEmpty()) {
            Text(
              text = extras.joinToString(" • "),
              color = textColor.copy(alpha = 0.8f),
              fontSize = stampSp(8.5f),
              fontFamily = fontFamily,
            )
          }

          if (config.showWatermark) {
            Spacer(Modifier.height(1.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              Text(
                text = "GPS Map Camera",
                color = textColor.copy(alpha = 0.65f),
                fontSize = stampSp(8f),
                fontFamily = fontFamily,
              )
            }
          }
        }

        if (sideContent != null && config.mapPosition == MapPosition.RIGHT) {
          Spacer(Modifier.width((2f * scale).dp))
          sideContent()
        }
      }
    }
  }
}
