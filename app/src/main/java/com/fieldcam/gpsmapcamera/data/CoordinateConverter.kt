package com.fieldcam.gpsmapcamera.data

import android.location.Location
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object CoordinateConverter {

  fun formatCoordinates(lat: Double, lng: Double, format: CoordinateFormat): String {
    if (lat == 0.0 && lng == 0.0) return "Acquiring GPS…"
    return when (format) {
      CoordinateFormat.DECIMAL ->
        String.format(Locale.US, "Lat %.6f Long %.6f", lat, lng)
      CoordinateFormat.DECIMAL_DEG ->
        String.format(Locale.US, "Lat %.6f° Long %.6f°", lat, lng)
      CoordinateFormat.DECIMAL_NSEW -> {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lng >= 0) "E" else "W"
        String.format(Locale.US, "Lat %.6f %s Long %.6f %s", abs(lat), ns, abs(lng), ew)
      }
      CoordinateFormat.DEC_MINS -> {
        "Lat ${toDegDecMin(lat, true)} Long ${toDegDecMin(lng, false)}"
      }
      CoordinateFormat.DMS_PREFIX -> {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lng >= 0) "E" else "W"
        "Lat $ns ${toDms(lat)} Long $ew ${toDms(lng)}"
      }
      CoordinateFormat.DMS_SUFFIX -> {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lng >= 0) "E" else "W"
        "Lat ${toDms(lat)} $ns Long ${toDms(lng)} $ew"
      }
      CoordinateFormat.UTM -> toUtm(lat, lng)
      CoordinateFormat.MGRS_USNG -> toMgrs(lat, lng)
    }
  }

  fun toDmsPair(lat: Double, lng: Double): String {
    val ns = if (lat >= 0) "N" else "S"
    val ew = if (lng >= 0) "E" else "W"
    return "${toDms(lat)}${ns}_${toDms(lng)}${ew}"
  }

  private fun toDegDecMin(value: Double, isLat: Boolean): String {
    val hemi = if (isLat) (if (value >= 0) "N" else "S") else (if (value >= 0) "E" else "W")
    val absVal = abs(value)
    val deg = floor(absVal).toInt()
    val min = (absVal - deg) * 60.0
    return String.format(Locale.US, "%d° %.4f' %s", deg, min, hemi)
  }

  private fun toDms(value: Double): String {
    val absVal = abs(value)
    val deg = floor(absVal).toInt()
    val minFull = (absVal - deg) * 60.0
    val min = floor(minFull).toInt()
    val sec = (minFull - min) * 60.0
    return String.format(Locale.US, "%d°%02d'%05.2f\"", deg, min, sec)
  }

  data class UtmCoord(
    val zone: Int,
    val letter: Char,
    val easting: Int,
    val northing: Int,
    val isNorthern: Boolean,
  )

  fun computeUtm(lat: Double, lng: Double): UtmCoord {
    val a = 6378137.0
    val eccSquared = 0.00669438
    val k0 = 0.9996
    val lngTemp = (lng + 180) - ((lng + 180) / 360).toInt() * 360 - 180
    val latRad = Math.toRadians(lat)
    val lngRad = Math.toRadians(lngTemp)
    var zone = ((lngTemp + 180) / 6).toInt() + 1
    if (lat in 56.0..64.0 && lngTemp in 3.0..12.0) zone = 32
    val lngOrigin = (zone - 1) * 6.0 - 180.0 + 3.0
    val lngOriginRad = Math.toRadians(lngOrigin)
    val eccPrimeSquared = eccSquared / (1 - eccSquared)
    val n = a / sqrt(1 - eccSquared * sin(latRad) * sin(latRad))
    val t = tan(latRad) * tan(latRad)
    val c = eccPrimeSquared * cos(latRad) * cos(latRad)
    val aCoef = cos(latRad) * (lngRad - lngOriginRad)
    val m = a * (
      (1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256) * latRad -
        (3 * eccSquared / 8 + 3 * eccSquared * eccSquared / 32 + 45 * eccSquared * eccSquared * eccSquared / 1024) * sin(2 * latRad) +
        (15 * eccSquared * eccSquared / 256 + 45 * eccSquared * eccSquared * eccSquared / 1024) * sin(4 * latRad) -
        (35 * eccSquared * eccSquared * eccSquared / 3072) * sin(6 * latRad)
      )
    val easting = k0 * n * (
      aCoef + (1 - t + c) * aCoef * aCoef * aCoef / 6.0 +
        (5 - 18 * t + t * t + 72 * c - 58 * eccPrimeSquared) * Math.pow(aCoef, 5.0) / 120.0
      ) + 500000.0
    var northing = k0 * (
      m + n * tan(latRad) * (
        aCoef * aCoef / 2.0 +
          (5 - t + 9 * c + 4 * c * c) * Math.pow(aCoef, 4.0) / 24.0 +
          (61 - 58 * t + t * t + 600 * c - 330 * eccPrimeSquared) * Math.pow(aCoef, 6.0) / 720.0
        )
      )
    if (lat < 0) northing += 10000000.0
    val letters = "CDEFGHJKLMNPQRSTUVWX"
    val letterIdx = ((lat + 80.0) / 8.0).toInt().coerceIn(0, letters.lastIndex)
    return UtmCoord(zone, letters[letterIdx], easting.toInt(), northing.toInt(), lat >= 0)
  }

  fun toUtm(lat: Double, lng: Double): String {
    val utm = computeUtm(lat, lng)
    return "${utm.zone}${utm.letter} ${utm.easting}E ${utm.northing}N"
  }

  fun toMgrs(lat: Double, lng: Double): String {
    val utm = computeUtm(lat, lng)
    val set = ((utm.zone - 1) % 6) + 1
    val colLetters = when ((set - 1) % 3) {
      0 -> "ABCDEFGH"
      1 -> "JKLMNPQR"
      else -> "STUVWXYZ"
    }
    val rowLetters = if (utm.zone % 2 == 1) "ABCDEFGHJKLMNPQRSTUV" else "FGHJKLMNPQRSTUVABCDE"
    val colIdx = ((utm.easting / 100000) - 1).coerceIn(0, colLetters.lastIndex)
    val rowIdx = ((utm.northing / 100000) % 20).coerceIn(0, rowLetters.lastIndex)
    val e = utm.easting % 100000
    val n = utm.northing % 100000
    return String.format(Locale.US, "%d%c %c%c %05d %05d", utm.zone, utm.letter, colLetters[colIdx], rowLetters[rowIdx], e, n)
  }

  /**
   * Open Location Code (Plus Code) 10-character encoder.
   */
  fun encodePlusCode(lat: Double, lng: Double, full: Boolean = true): String {
    if (lat == 0.0 && lng == 0.0) return "-"
    val alphabet = "23456789CFGHJMPQRVWX"
    var adjLat = (lat.coerceIn(-90.0, 90.0) + 90.0)
    var adjLng = (lng + 180.0) % 360.0
    if (adjLng < 0) adjLng += 360.0
    if (adjLat >= 180.0) adjLat = 179.999999

    val res = arrayOf(20.0, 1.0, 0.05, 0.0025, 0.000125)
    val sb = StringBuilder()
    for (i in 0 until 5) {
      val latDigit = floor(adjLat / res[i]).toInt().coerceIn(0, 19)
      val lngDigit = floor(adjLng / res[i]).toInt().coerceIn(0, 19)
      sb.append(alphabet[latDigit])
      sb.append(alphabet[lngDigit])
      adjLat -= latDigit * res[i]
      adjLng -= lngDigit * res[i]
      if (i == 3) sb.append('+')
    }
    val code = sb.toString()
    return if (full) code else code.substring(4)
  }

  fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val results = FloatArray(1)
    Location.distanceBetween(lat1, lng1, lat2, lng2, results)
    return results[0]
  }

  fun countryCodeToFlagEmoji(code: String): String {
    if (code.length != 2) return ""
    val upper = code.uppercase(Locale.US)
    val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
  }
}
