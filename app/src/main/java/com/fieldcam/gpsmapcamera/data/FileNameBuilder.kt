package com.fieldcam.gpsmapcamera.data

import com.fieldcam.gpsmapcamera.model.FileNameConfig
import com.fieldcam.gpsmapcamera.model.FileNameTokenType
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object FileNameBuilder {

  fun buildMediaFileName(
    config: FileNameConfig,
    location: ResolvedStampLocation,
    noteText: String,
    fullPlusCode: Boolean = true,
    timestampMs: Long = System.currentTimeMillis(),
  ): String {
    val parts = mutableListOf<String>()
    if (config.prefix.isNotBlank()) {
      parts += config.prefix.trim()
    }

    val dt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
    val tz = TimeZone.getDefault().getDisplayName(false, TimeZone.SHORT, Locale.US)

    for (token in config.tokens) {
      if (!token.enabled) continue
      val piece = when (token.type) {
        FileNameTokenType.DATE_TIME -> dt
        FileNameTokenType.SEQUENCE -> String.format(Locale.US, "%04d", config.sequenceNumber)
        FileNameTokenType.CUSTOM_1 -> config.custom1.trim()
        FileNameTokenType.CUSTOM_2 -> config.custom2.trim()
        FileNameTokenType.CUSTOM_3 -> config.custom3.trim()
        FileNameTokenType.ADDRESS -> {
          val addrParts = mutableListOf<String>()
          if (config.includeAddrLine1 && location.fullAddress.isNotBlank()) {
            addrParts += location.fullAddress.substringBefore(",")
          }
          if (config.includeCity && location.city.isNotBlank()) addrParts += location.city
          if (config.includeState && location.state.isNotBlank()) addrParts += location.state
          if (config.includeCountry && location.country.isNotBlank()) addrParts += location.country
          addrParts.joinToString("_")
        }
        FileNameTokenType.LAT_LONG -> {
          if (location.latitude == 0.0 && location.longitude == 0.0) "" else buildString {
            if (config.includeLatLngDecimal) {
              append(String.format(Locale.US, "%.4f_%.4f", location.latitude, location.longitude))
            }
            if (config.includeLatLngDms) {
              if (isNotEmpty()) append("_")
              append(CoordinateConverter.toDmsPair(location.latitude, location.longitude))
            }
          }
        }
        FileNameTokenType.PLUS_CODE -> {
          if (location.latitude == 0.0 && location.longitude == 0.0) "" else
            CoordinateConverter.encodePlusCode(location.latitude, location.longitude, fullPlusCode)
        }
        FileNameTokenType.TIMEZONE -> tz
        FileNameTokenType.NOTE -> noteText.trim()
      }
      if (piece.isNotBlank()) parts += piece
    }

    if (config.suffix.isNotBlank()) {
      parts += config.suffix.trim()
    }

    val raw = if (parts.isEmpty()) "GMC_$dt" else parts.joinToString("_")
    val sanitized = raw
      .replace(":", "_")
      .replace(".", "_")
      .replace("/", "_")
      .replace("\\", "_")
      .replace("\"", "")
      .replace(Regex("\\s+"), "_")
      .replace(Regex("_+"), "_")
      .trim('_')

    return if (sanitized.length > 175) sanitized.substring(0, 175) else sanitized
  }
}
