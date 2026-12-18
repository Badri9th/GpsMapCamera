package com.fieldcam.gpsmapcamera.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class AppVersionManifest(
  val versionCode: Int,
  val versionName: String,
  val apkUrl: String,
  val releaseNotes: String = "",
  val mandatory: Boolean = false,
  val publishedAt: String = "",
)

data class UpdateCheckResult(
  val updateAvailable: Boolean,
  val manifest: AppVersionManifest? = null,
  val errorMessage: String? = null,
)

object AppUpdateManager {
  const val RELEASE_VERSION_JSON_URL =
    "https://github.com/Badri9th/GpsMapCamera/releases/latest/download/version.json"
  const val FALLBACK_VERSION_JSON_URL =
    "https://raw.githubusercontent.com/Badri9th/GpsMapCamera/main/version.json"

  private val json = Json { ignoreUnknownKeys = true }

  private fun openWithRedirects(urlString: String, maxHops: Int = 6): HttpURLConnection {
    var currentUrl = urlString
    repeat(maxHops) {
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = true
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "GpsMapCamera-Android-Updater")
        setRequestProperty("Accept-Encoding", "identity")
      }
      val code = conn.responseCode
      if (code in setOf(301, 302, 303, 307, 308)) {
        val nextLoc = conn.getHeaderField("Location")
        conn.disconnect()
        if (nextLoc.isNullOrBlank()) throw IllegalStateException("Redirect without Location header")
        currentUrl = URL(URL(currentUrl), nextLoc).toString()
      } else {
        return conn
      }
    }
    throw IllegalStateException("Too many HTTP redirects")
  }

  private fun fetchManifestFromUrl(url: String): AppVersionManifest? {
    val conn = openWithRedirects(url)
    return try {
      if (conn.responseCode !in 200..299) return null
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      json.decodeFromString<AppVersionManifest>(body)
    } finally {
      conn.disconnect()
    }
  }

  suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
    runCatching {
      val manifest = fetchManifestFromUrl(RELEASE_VERSION_JSON_URL)
        ?: fetchManifestFromUrl(FALLBACK_VERSION_JSON_URL)
        ?: return@withContext UpdateCheckResult(
          updateAvailable = false,
          errorMessage = "Unable to reach version.json on GitHub.",
        )

      UpdateCheckResult(
        updateAvailable = manifest.versionCode > currentVersionCode,
        manifest = manifest,
      )
    }.getOrElse { err ->
      UpdateCheckResult(
        updateAvailable = false,
        errorMessage = err.message ?: "Network error while checking updates",
      )
    }
  }

  suspend fun downloadApk(
    context: Context,
    apkUrl: String,
    onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit,
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val targetFile = File(updatesDir, "GpsMapCamera-update.apk")
      val tempFile = File(updatesDir, "GpsMapCamera-update.apk.part")
      if (tempFile.exists()) tempFile.delete()

      val conn = openWithRedirects(apkUrl)
      try {
        if (conn.responseCode !in 200..299) {
          throw IllegalStateException("HTTP ${conn.responseCode} downloading APK")
        }
        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1
        conn.inputStream.use { input ->
          FileOutputStream(tempFile).use { output ->
            val buf = ByteArray(16 * 1024)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              output.write(buf, 0, read)
              downloaded += read
              val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
              if (pct != lastPct || total <= 0L) {
                lastPct = pct
                onProgress(pct, downloaded, total)
              }
            }
          }
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
          tempFile.copyTo(targetFile, overwrite = true)
          tempFile.delete()
        }
        onProgress(100, downloaded, downloaded)
        targetFile
      } finally {
        conn.disconnect()
      }
    }
  }

  fun canInstallPackages(context: Context): Boolean =
    context.packageManager.canRequestPackageInstalls()

  fun buildUnknownSourcesSettingsIntent(context: Context): Intent =
    Intent(
      Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    return Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }
}
