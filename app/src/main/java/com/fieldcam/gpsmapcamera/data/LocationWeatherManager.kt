package com.fieldcam.gpsmapcamera.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.WeatherState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

class LocationWeatherManager(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val fusedClient: FusedLocationProviderClient =
    LocationServices.getFusedLocationProviderClient(context)
  private val cachePrefs = context.getSharedPreferences("offline_geo_cache", Context.MODE_PRIVATE)

  private val _location = MutableStateFlow(loadInitialLocationState())
  val location: StateFlow<LiveLocationState> = _location.asStateFlow()

  private val _weather = MutableStateFlow(loadCachedWeatherState())
  val weather: StateFlow<WeatherState> = _weather.asStateFlow()

  private var lastGeocodedLat = 0.0
  private var lastGeocodedLng = 0.0
  private var lastWeatherFetchMs = 0L
  private var isTracking = false

  private val callback = object : LocationCallback() {
    override fun onLocationResult(result: LocationResult) {
      val loc = result.lastLocation ?: return
      handleLocationUpdate(loc)
    }
  }

  @SuppressLint("MissingPermission")
  fun startTracking() {
    if (isTracking) return
    isTracking = true
    fusedClient.lastLocation.addOnSuccessListener { loc ->
      if (loc != null) handleLocationUpdate(loc)
    }
    val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
      .setMinUpdateIntervalMillis(2000L)
      .build()
    runCatching {
      fusedClient.requestLocationUpdates(req, callback, Looper.getMainLooper())
    }
  }

  fun stopTracking() {
    if (!isTracking) return
    isTracking = false
    fusedClient.removeLocationUpdates(callback)
  }

  @SuppressLint("MissingPermission")
  fun refreshOnce() {
    fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
      .addOnSuccessListener { loc ->
        if (loc != null) {
          lastWeatherFetchMs = 0L
          lastGeocodedLat = 0.0
          handleLocationUpdate(loc)
        }
      }
  }

  private fun handleLocationUpdate(loc: Location) {
    val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      loc.isMock
    } else {
      @Suppress("DEPRECATION")
      loc.isFromMockProvider
    }

    _location.value = _location.value.copy(
      latitude = loc.latitude,
      longitude = loc.longitude,
      altitudeMeters = loc.altitude,
      accuracyMeters = loc.accuracy,
      hasFix = true,
      isMockLocation = isMock,
    )

    val movedEnough = CoordinateConverter.distanceMeters(
      lastGeocodedLat, lastGeocodedLng, loc.latitude, loc.longitude
    ) > 35f || lastGeocodedLat == 0.0

    if (movedEnough) {
      lastGeocodedLat = loc.latitude
      lastGeocodedLng = loc.longitude
      scope.launch {
        val addr = reverseGeocode(loc.latitude, loc.longitude)
        if (addr != null) {
          val line1 = listOfNotNull(
            addr.featureName?.takeIf { it != addr.postalCode && it != addr.locality },
            addr.thoroughfare,
            addr.subLocality
          ).distinct().joinToString(", ").ifBlank {
            addr.getAddressLine(0)?.substringBefore(",") ?: "Current Location"
          }
          val city = addr.locality ?: addr.subAdminArea ?: ""
          val state = addr.adminArea ?: ""
          val country = addr.countryName ?: ""
          val countryCode = addr.countryCode ?: ""
          val pincode = addr.postalCode ?: ""
          saveCachedPlace(loc.latitude, loc.longitude, line1, city, state, country, countryCode, pincode)
          _location.value = _location.value.copy(
            line1Address = line1,
            city = city,
            state = state,
            country = country,
            countryCode = countryCode,
            pincode = pincode,
          )
        } else {
          val cached = findNearestCachedPlace(loc.latitude, loc.longitude, maxDistMeters = 5000f)
          if (cached != null) {
            _location.value = _location.value.copy(
              line1Address = cached.optString("line1").ifBlank { "Offline GPS Active" },
              city = cached.optString("city"),
              state = cached.optString("state"),
              country = cached.optString("country"),
              countryCode = cached.optString("countryCode"),
              pincode = cached.optString("pincode"),
            )
          } else if (_location.value.line1Address == "Acquiring GPS signal…") {
            _location.value = _location.value.copy(line1Address = "GPS Coordinates Active")
          }
        }
      }
    }

    val now = System.currentTimeMillis()
    if (now - lastWeatherFetchMs > 5 * 60 * 1000L) {
      lastWeatherFetchMs = now
      scope.launch {
        fetchOpenMeteo(loc.latitude, loc.longitude)
      }
    }
  }

  suspend fun reverseGeocode(lat: Double, lng: Double): Address? = withContext(Dispatchers.IO) {
    if (!Geocoder.isPresent()) return@withContext null
    val geocoder = Geocoder(context, Locale.getDefault())
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocation(lat, lng, 1) { list ->
            cont.resume(list.firstOrNull())
          }
        }
      } else {
        @Suppress("DEPRECATION")
        geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
      }
    }.getOrNull()
  }

  suspend fun forwardGeocode(query: String): List<Address> = withContext(Dispatchers.IO) {
    if (!Geocoder.isPresent() || query.isBlank()) return@withContext emptyList()
    val geocoder = Geocoder(context, Locale.getDefault())
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocationName(query, 5) { list ->
            cont.resume(list)
          }
        }
      } else {
        @Suppress("DEPRECATION")
        geocoder.getFromLocationName(query, 5) ?: emptyList()
      }
    }.getOrDefault(emptyList())
  }

  private fun fetchOpenMeteo(lat: Double, lng: Double) {
    var temp: Float? = _weather.value.temperatureC
    var humidity: Int? = _weather.value.humidityPercent
    var windMs: Float? = _weather.value.windSpeedMs
    var pressure: Float? = _weather.value.pressureHpa
    var wCode = _weather.value.weatherCode
    var wLabel = _weather.value.weatherLabel
    var aqi: Int? = _weather.value.aqiValue

    runCatching {
      val url = URL(
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng" +
          "&current=temperature_2m,relative_humidity_2m,surface_pressure,wind_speed_10m,weather_code" +
          "&wind_speed_unit=ms"
      )
      val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 7000
        readTimeout = 7000
      }
      if (conn.responseCode == 200) {
        val body = conn.inputStream.bufferedReader().readText()
        val cur = JSONObject(body).optJSONObject("current")
        if (cur != null) {
          temp = cur.optDouble("temperature_2m").toFloat()
          humidity = cur.optInt("relative_humidity_2m")
          pressure = cur.optDouble("surface_pressure").toFloat()
          windMs = cur.optDouble("wind_speed_10m").toFloat()
          wCode = cur.optInt("weather_code", -1)
          wLabel = weatherCodeToLabel(wCode)
        }
      }
      conn.disconnect()
    }

    runCatching {
      val aqiUrl = URL(
        "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lng&current=us_aqi"
      )
      val conn = (aqiUrl.openConnection() as HttpURLConnection).apply {
        connectTimeout = 7000
        readTimeout = 7000
      }
      if (conn.responseCode == 200) {
        val body = conn.inputStream.bufferedReader().readText()
        val cur = JSONObject(body).optJSONObject("current")
        if (cur != null && cur.has("us_aqi")) {
          aqi = cur.optInt("us_aqi")
        }
      }
      conn.disconnect()
    }

    val updatedWeather = WeatherState(
      temperatureC = temp,
      humidityPercent = humidity,
      windSpeedMs = windMs,
      pressureHpa = pressure,
      weatherLabel = wLabel,
      weatherCode = wCode,
      aqiValue = aqi,
      lastUpdatedMs = System.currentTimeMillis(),
    )
    _weather.value = updatedWeather
    saveCachedWeatherState(updatedWeather)
  }

  private fun loadInitialLocationState(): LiveLocationState {
    val raw = cachePrefs.getString("places_v1", null) ?: return LiveLocationState()
    val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return LiveLocationState()
    val first = arr.optJSONObject(0) ?: return LiveLocationState()
    return LiveLocationState(
      latitude = first.optDouble("lat", 0.0),
      longitude = first.optDouble("lng", 0.0),
      hasFix = false,
      line1Address = first.optString("line1", "Acquiring GPS signal…"),
      city = first.optString("city"),
      state = first.optString("state"),
      country = first.optString("country"),
      countryCode = first.optString("countryCode"),
      pincode = first.optString("pincode"),
    )
  }

  private fun saveCachedPlace(
    lat: Double,
    lng: Double,
    line1: String,
    city: String,
    state: String,
    country: String,
    countryCode: String,
    pincode: String,
  ) {
    runCatching {
      val arr = cachePrefs.getString("places_v1", null)?.let { JSONArray(it) } ?: JSONArray()
      val next = JSONArray()
      next.put(
        JSONObject().apply {
          put("lat", lat)
          put("lng", lng)
          put("line1", line1)
          put("city", city)
          put("state", state)
          put("country", country)
          put("countryCode", countryCode)
          put("pincode", pincode)
        }
      )
      for (i in 0 until arr.length()) {
        if (next.length() >= 40) break
        val obj = arr.optJSONObject(i) ?: continue
        val dist = CoordinateConverter.distanceMeters(
          lat, lng, obj.optDouble("lat"), obj.optDouble("lng")
        )
        if (dist > 80f) next.put(obj)
      }
      cachePrefs.edit().putString("places_v1", next.toString()).apply()
    }
  }

  private fun findNearestCachedPlace(lat: Double, lng: Double, maxDistMeters: Float): JSONObject? {
    val raw = cachePrefs.getString("places_v1", null) ?: return null
    val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null
    var best: JSONObject? = null
    var bestDist = maxDistMeters
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val d = CoordinateConverter.distanceMeters(lat, lng, obj.optDouble("lat"), obj.optDouble("lng"))
      if (d <= bestDist) {
        bestDist = d
        best = obj
      }
    }
    return best
  }

  private fun saveCachedWeatherState(w: WeatherState) {
    if (w.temperatureC == null && w.aqiValue == null) return
    runCatching {
      val obj = JSONObject().apply {
        w.temperatureC?.let { put("temp", it.toDouble()) }
        w.humidityPercent?.let { put("hum", it) }
        w.windSpeedMs?.let { put("wind", it.toDouble()) }
        w.pressureHpa?.let { put("pres", it.toDouble()) }
        put("label", w.weatherLabel)
        put("code", w.weatherCode)
        w.aqiValue?.let { put("aqi", it) }
        put("ts", w.lastUpdatedMs)
      }
      cachePrefs.edit().putString("weather_v1", obj.toString()).apply()
    }
  }

  private fun loadCachedWeatherState(): WeatherState {
    val raw = cachePrefs.getString("weather_v1", null) ?: return WeatherState()
    return runCatching {
      val obj = JSONObject(raw)
      WeatherState(
        temperatureC = if (obj.has("temp")) obj.optDouble("temp").toFloat() else null,
        humidityPercent = if (obj.has("hum")) obj.optInt("hum") else null,
        windSpeedMs = if (obj.has("wind")) obj.optDouble("wind").toFloat() else null,
        pressureHpa = if (obj.has("pres")) obj.optDouble("pres").toFloat() else null,
        weatherLabel = obj.optString("label", "--"),
        weatherCode = obj.optInt("code", -1),
        aqiValue = if (obj.has("aqi")) obj.optInt("aqi") else null,
        lastUpdatedMs = obj.optLong("ts", 0L),
      )
    }.getOrDefault(WeatherState())
  }

  private fun weatherCodeToLabel(code: Int): String = when (code) {
    0 -> "Clear"
    1, 2 -> "Partly Cloudy"
    3 -> "Overcast"
    45, 48 -> "Foggy"
    51, 53, 55 -> "Drizzle"
    61, 63, 65 -> "Rain"
    71, 73, 75 -> "Snow"
    80, 81, 82 -> "Showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Clear"
  }
}
