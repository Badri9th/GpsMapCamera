package com.fieldcam.gpsmapcamera.data

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.fieldcam.gpsmapcamera.model.SensorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

class SensorTelemetryManager(context: Context) : SensorEventListener {
  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var soundJob: Job? = null

  private val _sensors = MutableStateFlow(SensorState())
  val sensors: StateFlow<SensorState> = _sensors.asStateFlow()

  private val gravity = FloatArray(3)
  private val geomagnetic = FloatArray(3)
  private var hasAccel = false
  private var hasMag = false

  fun start(enableSoundMeter: Boolean = false) {
    accelerometer?.let {
      sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
    }
    magnetometer?.let {
      sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
    }
    if (enableSoundMeter) startSoundMeter()
  }

  fun stop() {
    sensorManager.unregisterListener(this)
    stopSoundMeter()
  }

  @SuppressLint("MissingPermission")
  fun startSoundMeter() {
    if (soundJob?.isActive == true) return
    soundJob = scope.launch {
      val sampleRate = 44100
      val bufSize = AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      ).coerceAtLeast(2048)

      val recorder = runCatching {
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          sampleRate,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          bufSize,
        )
      }.getOrNull() ?: return@launch

      if (recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder.release()
        return@launch
      }

      val buffer = ShortArray(bufSize / 2)
      runCatching {
        recorder.startRecording()
        while (isActive) {
          val read = recorder.read(buffer, 0, buffer.size)
          if (read > 0) {
            var sumSq = 0.0
            for (i in 0 until read) {
              val s = buffer[i].toDouble()
              sumSq += s * s
            }
            val rms = sqrt(sumSq / read)
            val db = if (rms > 1.0) (20.0 * log10(rms)).toFloat().coerceIn(0f, 120f) else 0f
            _sensors.value = _sensors.value.copy(soundDb = db)
          }
          delay(450L)
        }
      }
      runCatching {
        recorder.stop()
        recorder.release()
      }
    }
  }

  fun stopSoundMeter() {
    soundJob?.cancel()
    soundJob = null
  }

  override fun onSensorChanged(event: SensorEvent) {
    when (event.sensor.type) {
      Sensor.TYPE_ACCELEROMETER -> {
        System.arraycopy(event.values, 0, gravity, 0, 3)
        hasAccel = true
        val gx = gravity[0]
        val gy = gravity[1]
        val gz = gravity[2]
        val roll = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
        val pitch = Math.toDegrees(atan2(gz.toDouble(), sqrt((gx * gx + gy * gy).toDouble()))).toFloat()
        _sensors.value = _sensors.value.copy(rollDeg = roll, pitchDeg = pitch)
      }
      Sensor.TYPE_MAGNETIC_FIELD -> {
        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
        hasMag = true
        val mx = geomagnetic[0]
        val my = geomagnetic[1]
        val mz = geomagnetic[2]
        val magUt = sqrt(mx * mx + my * my + mz * mz)
        _sensors.value = _sensors.value.copy(magneticFieldUt = magUt)
      }
    }

    if (hasAccel && hasMag) {
      val rMat = FloatArray(9)
      val iMat = FloatArray(9)
      if (SensorManager.getRotationMatrix(rMat, iMat, gravity, geomagnetic)) {
        val orientation = FloatArray(3)
        SensorManager.getOrientation(rMat, orientation)
        var azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
        if (azimuth < 0) azimuth += 360f
        if (abs(_sensors.value.azimuthDeg - azimuth) >= 1f) {
          _sensors.value = _sensors.value.copy(
            azimuthDeg = azimuth,
            compassCardinal = degreesToCardinal(azimuth),
          )
        }
      }
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

  private fun degreesToCardinal(deg: Float): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = ((deg + 22.5f) / 45f).roundToInt() % 8
    return dirs[idx.coerceIn(0, 7)]
  }
}
