package com.fieldcam.gpsmapcamera.data

import com.fieldcam.gpsmapcamera.model.BackupPayload
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated AES-GCM backup encryption for .gmc Location & Note backups.
 */
object BackupCrypto {
  private val magicHeader = byteArrayOf('G'.code.toByte(), 'M'.code.toByte(), 'C'.code.toByte(), 0x01)
  private val salt = "FieldCam_GMC_Backup_Salt_v1".toByteArray(Charsets.UTF_8)
  private const val IV_LEN = 12
  private const val TAG_BITS = 128

  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

  private fun deriveKey(passphrase: String): SecretKeySpec {
    val spec = PBEKeySpec(passphrase.toCharArray(), salt, 10000, 256)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val keyBytes = factory.generateSecret(spec).encoded
    return SecretKeySpec(keyBytes, "AES")
  }

  fun encrypt(payload: BackupPayload, passphrase: String = "GpsMapCameraBackup"): ByteArray {
    val plain = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
    val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase), GCMParameterSpec(TAG_BITS, iv))
    val encrypted = cipher.doFinal(plain)
    return ByteBuffer.allocate(magicHeader.size + IV_LEN + encrypted.size)
      .put(magicHeader)
      .put(iv)
      .put(encrypted)
      .array()
  }

  fun decrypt(bytes: ByteArray, passphrase: String = "GpsMapCameraBackup"): BackupPayload? {
    return runCatching {
      if (bytes.size <= magicHeader.size + IV_LEN) return null
      for (i in magicHeader.indices) {
        if (bytes[i] != magicHeader[i]) return null
      }
      val iv = bytes.copyOfRange(magicHeader.size, magicHeader.size + IV_LEN)
      val cipherBytes = bytes.copyOfRange(magicHeader.size + IV_LEN, bytes.size)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase), GCMParameterSpec(TAG_BITS, iv))
      val plain = cipher.doFinal(cipherBytes)
      json.decodeFromString<BackupPayload>(String(plain, Charsets.UTF_8))
    }.getOrNull()
  }
}
