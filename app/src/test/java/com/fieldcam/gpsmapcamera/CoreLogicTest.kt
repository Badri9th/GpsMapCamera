package com.fieldcam.gpsmapcamera

import com.fieldcam.gpsmapcamera.data.BackupCrypto
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.data.FileNameBuilder
import com.fieldcam.gpsmapcamera.model.BackupPayload
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import com.fieldcam.gpsmapcamera.model.FileNameConfig
import com.fieldcam.gpsmapcamera.model.FileNameToken
import com.fieldcam.gpsmapcamera.model.FileNameTokenType
import com.fieldcam.gpsmapcamera.model.NotePreset
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SavedLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

  @Test
  fun coordinateFormatsRenderExpectedShapes() {
    val lat = 21.1702
    val lng = 72.8311

    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DECIMAL).contains("21.170200"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DECIMAL_DEG).contains("°"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DECIMAL_NSEW).contains("N"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DMS_PREFIX).contains("Lat N"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DMS_SUFFIX).contains("E"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.UTM).contains("43Q"))
    assertTrue(CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.MGRS_USNG).startsWith("43Q"))
  }

  @Test
  fun plusCodeEncodesFullAndShort() {
    val full = CoordinateConverter.encodePlusCode(21.1702, 72.8311, full = true)
    val shortCode = CoordinateConverter.encodePlusCode(21.1702, 72.8311, full = false)
    assertTrue(full.contains("+"))
    assertEquals(full.substring(4), shortCode)
  }

  @Test
  fun fileNameBuilderSanitizesAndAppliesTokens() {
    val cfg = FileNameConfig(
      prefix = "SURVEY",
      suffix = "V1",
      custom1 = "Bridge:East",
      sequenceNumber = 42,
      tokens = listOf(
        FileNameToken(FileNameTokenType.SEQUENCE, true),
        FileNameToken(FileNameTokenType.CUSTOM_1, true),
        FileNameToken(FileNameTokenType.ADDRESS, true),
      ),
    )
    val loc = ResolvedStampLocation(
      latitude = 21.1702,
      longitude = 72.8311,
      fullAddress = "VIP Road, Surat, Gujarat, India",
      shortAddress = "Surat, Gujarat, India",
      city = "Surat",
      state = "Gujarat",
      country = "India",
      countryCode = "IN",
    )
    val name = FileNameBuilder.buildMediaFileName(cfg, loc, "Check.1", timestampMs = 1700000000000L)
    assertTrue(name.startsWith("SURVEY_0042_Bridge_East_Surat"))
    assertTrue(name.endsWith("_V1"))
    assertTrue(!name.contains(":"))
    assertTrue(!name.contains("."))
  }

  @Test
  fun backupCryptoRoundTripAndTamperRejection() {
    val payload = BackupPayload(
      locations = listOf(
        SavedLocation("1", "Site A", "Road 1", "Surat", "Gujarat", "India", "", 21.17, 72.83, 150)
      ),
      notes = listOf(NotePreset("n1", "Tag", "#Verified")),
    )
    val encrypted = BackupCrypto.encrypt(payload)
    val decrypted = BackupCrypto.decrypt(encrypted)
    assertNotNull(decrypted)
    assertEquals("Site A", decrypted?.locations?.first()?.title)
    assertEquals("#Verified", decrypted?.notes?.first()?.content)

    val tampered = encrypted.copyOf()
    tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
    assertNull(BackupCrypto.decrypt(tampered))
  }
}
