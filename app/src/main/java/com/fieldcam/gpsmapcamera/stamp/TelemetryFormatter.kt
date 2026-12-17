package com.fieldcam.gpsmapcamera.stamp

import android.location.Address
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import com.fieldcam.gpsmapcamera.model.DistanceUnit
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.PressureUnit
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SavedLocation
import com.fieldcam.gpsmapcamera.model.SensorState
import com.fieldcam.gpsmapcamera.model.StampConfig
import com.fieldcam.gpsmapcamera.model.TempUnit
import com.fieldcam.gpsmapcamera.model.WeatherState
import com.fieldcam.gpsmapcamera.model.WindUnit
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TelemetryFormatter {
  private val df2 = DecimalFormat("##.##")

  fun resolveLocation(
    live: LiveLocationState,
    savedLocations: List<SavedLocation>,
    selectedManualId: String?,
  ): ResolvedStampLocation {
    if (selectedManualId != null) {
      val manual = savedLocations.firstOrNull { it.id == selectedManualId }
      if (manual != null) {
        val dist = if (live.hasFix) {
          CoordinateConverter.distanceMeters(live.latitude, live.longitude, manual.latitude, manual.longitude)
        } else Float.MAX_VALUE
        val allowed = !manual.enforceGeofence || (live.hasFix && dist <= manual.radiusMeters)
        if (allowed) {
          val shortAddr = listOf(manual.city, manual.state, manual.country)
            .filter { it.isNotBlank() }.joinToString(", ").ifBlank { manual.title }
          val fullAddr = listOf(manual.line1Address, manual.city, manual.state, manual.pincode, manual.country)
            .filter { it.isNotBlank() }.joinToString(", ").ifBlank { manual.title }
          val usePin = manual.usePinCoordinates || !live.hasFix
          return ResolvedStampLocation(
            latitude = if (usePin) manual.latitude else live.latitude,
            longitude = if (usePin) manual.longitude else live.longitude,
            fullAddress = fullAddr,
            shortAddress = shortAddr,
            city = manual.city,
            state = manual.state,
            country = manual.country,
            countryCode = live.countryCode,
            isManualInRange = true,
            manualTitle = manual.title,
          )
        }
      }
    }

    return ResolvedStampLocation(
      latitude = live.latitude,
      longitude = live.longitude,
      fullAddress = live.fullAddress,
      shortAddress = live.shortAddress.ifBlank { live.line1Address },
      city = live.city,
      state = live.state,
      country = live.country,
      countryCode = live.countryCode,
      isManualInRange = false,
    )
  }

  fun addressToResolvedLocation(
    lat: Double,
    lng: Double,
    addr: Address?,
  ): ResolvedStampLocation {
    if (addr == null) {
      val coordLabel = CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DECIMAL)
      return ResolvedStampLocation(
        latitude = lat,
        longitude = lng,
        fullAddress = coordLabel,
        shortAddress = "Custom GPS Location",
        city = "",
        state = "",
        country = "",
        countryCode = "",
      )
    }
    val line1 = listOfNotNull(
      addr.featureName?.takeIf { it != addr.postalCode && it != addr.locality },
      addr.thoroughfare,
      addr.subLocality,
    ).distinct().joinToString(", ").ifBlank {
      addr.getAddressLine(0)?.substringBefore(",") ?: "Picked Location"
    }
    val city = addr.locality ?: addr.subAdminArea ?: ""
    val state = addr.adminArea ?: ""
    val country = addr.countryName ?: ""
    val pincode = addr.postalCode ?: ""
    val shortAddr = listOf(city, state, country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { line1 }
    val fullAddr = listOf(line1, city, state, pincode, country).filter { it.isNotBlank() }.joinToString(", ")
    return ResolvedStampLocation(
      latitude = lat,
      longitude = lng,
      fullAddress = fullAddr.ifBlank { shortAddr },
      shortAddress = shortAddr,
      city = city,
      state = state,
      country = country,
      countryCode = addr.countryCode ?: "",
    )
  }

  fun formatAltitude(meters: Double, unit: DistanceUnit): String = when (unit) {
    DistanceUnit.METERS -> "${df2.format(meters)} m"
    DistanceUnit.FEET -> "${(meters * 3.28084).toInt()} ft"
  }

  fun formatAccuracy(meters: Float, unit: DistanceUnit): String = when (unit) {
    DistanceUnit.METERS -> "${df2.format(meters)} m"
    DistanceUnit.FEET -> "${(meters * 3.28084).toInt()} ft"
  }

  fun formatTemperature(tempC: Float?, unit: TempUnit): String {
    if (tempC == null) return "--"
    return when (unit) {
      TempUnit.CELSIUS -> "${df2.format(tempC)} °C"
      TempUnit.FAHRENHEIT -> "${df2.format(tempC * 9f / 5f + 32f)} °F"
    }
  }

  fun formatWind(windMs: Float?, unit: WindUnit): String {
    if (windMs == null) return "--"
    return when (unit) {
      WindUnit.KMH -> "${df2.format(windMs * 3.6)} km/h"
      WindUnit.MPH -> "${df2.format(windMs * 2.23694)} mph"
      WindUnit.MS -> "${df2.format(windMs)} m/s"
      WindUnit.KNOTS -> "${df2.format(windMs * 1.94384)} kt"
    }
  }

  fun formatPressure(hpa: Float?, unit: PressureUnit): String {
    if (hpa == null) return "--"
    return when (unit) {
      PressureUnit.HPA -> "${df2.format(hpa)} hPa"
      PressureUnit.MMHG -> "${df2.format(hpa * 0.75006)} mmHg"
      PressureUnit.INHG -> "${df2.format(hpa * 0.02953)} inHg"
    }
  }

  fun formatAqi(aqi: Int?): String {
    if (aqi == null) return "AQI: --"
    val label = when {
      aqi <= 50 -> "Good"
      aqi <= 100 -> "Moderate"
      aqi <= 150 -> "Unhealthy (Sens.)"
      aqi <= 200 -> "Unhealthy"
      aqi <= 300 -> "Very Unhealthy"
      else -> "Hazardous"
    }
    return "AQI: $aqi ($label)"
  }

  fun formatDateTime(config: StampConfig, timeMs: Long = System.currentTimeMillis()): String {
    val pattern = if (config.use24Hour) {
      config.dateFormatPattern.replace("hh", "HH").replace(" a", "")
    } else {
      config.dateFormatPattern
    }
    return runCatching {
      SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeMs))
    }.getOrElse {
      SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(timeMs))
    }
  }

  fun formatTimezone(): String {
    val tz = TimeZone.getDefault()
    val offsetHrs = tz.rawOffset / (1000 * 60 * 60)
    val offsetMins = Math.abs(tz.rawOffset / (1000 * 60)) % 60
    val sign = if (offsetHrs >= 0) "+" else "-"
    return String.format(Locale.US, "GMT%s%02d:%02d (%s)", sign, Math.abs(offsetHrs), offsetMins, tz.id)
  }

  fun formatCompass(sensors: SensorState): String =
    "${sensors.azimuthDeg.toInt()}° ${sensors.compassCardinal}"

  fun formatMagnetic(sensors: SensorState): String =
    "${sensors.magneticFieldUt.toInt()} µT"

  fun formatSound(sensors: SensorState): String =
    "${sensors.soundDb.toInt()} dB"

  fun buildQrPayload(loc: ResolvedStampLocation, timeMs: Long): String {
    val dt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timeMs))
    return "https://maps.google.com/?q=${loc.latitude},${loc.longitude}\n${loc.fullAddress}\n$dt"
  }

  fun formatSummaryChips(
    config: StampConfig,
    live: LiveLocationState,
    weather: WeatherState,
    sensors: SensorState,
  ): List<String> {
    val chips = mutableListOf<String>()
    if (config.showWeather) chips += "🌡 ${formatTemperature(weather.temperatureC, config.tempUnit)}"
    if (config.showHumidity && weather.humidityPercent != null) chips += "💧 ${weather.humidityPercent}%"
    if (config.showWind) chips += "💨 ${formatWind(weather.windSpeedMs, config.windUnit)}"
    if (config.showPressure) chips += "⏱ ${formatPressure(weather.pressureHpa, config.pressureUnit)}"
    if (config.showAltitude) chips += "⛰ ${formatAltitude(live.altitudeMeters, config.distanceUnit)}"
    if (config.showAccuracy && live.hasFix) chips += "🎯 ±${formatAccuracy(live.accuracyMeters, config.distanceUnit)}"
    if (config.showCompass) chips += "🧭 ${formatCompass(sensors)}"
    if (config.showAzimuth) chips += "📐 ${sensors.azimuthDeg.toInt()}°"
    if (config.showMagneticField) chips += "🧲 ${formatMagnetic(sensors)}"
    if (config.showSoundLevel && sensors.soundDb > 0f) chips += "🔊 ${formatSound(sensors)}"
    if (config.showAqi) chips += formatAqi(weather.aqiValue)
    return chips
  }
}
