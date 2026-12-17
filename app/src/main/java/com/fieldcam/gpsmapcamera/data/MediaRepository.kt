package com.fieldcam.gpsmapcamera.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.fieldcam.gpsmapcamera.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeleteBatchResult(
  val deletedUris: Set<String>,
  val systemConsentIntentSender: IntentSender?,
  val pendingItems: List<MediaItem>,
)

object MediaRepository {

  suspend fun loadCapturedMedia(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
    val result = mutableListOf<MediaItem>()
    result += queryMedia(context, isVideo = false)
    result += queryMedia(context, isVideo = true)
    result.sortedByDescending { it.dateAddedSec }
  }

  private fun queryMedia(context: Context, isVideo: Boolean): List<MediaItem> {
    val items = mutableListOf<MediaItem>()
    val collection = if (isVideo) {
      MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    } else {
      MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    val projection = arrayOf(
      MediaStore.MediaColumns._ID,
      MediaStore.MediaColumns.DISPLAY_NAME,
      MediaStore.MediaColumns.RELATIVE_PATH,
      MediaStore.MediaColumns.DATE_ADDED,
      MediaStore.MediaColumns.SIZE,
      MediaStore.MediaColumns.WIDTH,
      MediaStore.MediaColumns.HEIGHT,
    )

    val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
    val selectionArgs = arrayOf("%GPS Map Camera%")
    val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

    context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
      val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
      val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
      val pathCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
      val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
      val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
      val wCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
      val hCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)

      while (cursor.moveToNext()) {
        val id = cursor.getLong(idCol)
        val uri = ContentUris.withAppendedId(collection, id)
        val name = cursor.getString(nameCol) ?: "media"
        val relPath = cursor.getString(pathCol) ?: ""
        val folder = relPath.trimEnd('/').substringAfterLast('/').ifBlank { "GPS Map Camera" }
        val dateSec = cursor.getLong(dateCol)
        val size = cursor.getLong(sizeCol)
        val width = cursor.getInt(wCol)
        val height = cursor.getInt(hCol)

        var lat: Double? = null
        var lng: Double? = null
        var addrHint = ""
        if (!isVideo) {
          val exifUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
          } else uri
          runCatching {
            context.contentResolver.openInputStream(exifUri)?.use { stream ->
              val exif = ExifInterface(stream)
              val latLong = exif.latLong
              if (latLong != null) {
                lat = latLong[0]
                lng = latLong[1]
              }
              addrHint = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION) ?: ""
            }
          }
        } else {
          runCatching {
            val mmr = android.media.MediaMetadataRetriever()
            mmr.setDataSource(context, uri)
            val isoLoc = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_LOCATION)
            mmr.release()
            if (!isoLoc.isNullOrBlank()) {
              val match = Regex("([+-]\\d+\\.\\d+)([+-]\\d+\\.\\d+)").find(isoLoc)
              if (match != null) {
                lat = match.groupValues[1].toDoubleOrNull()
                lng = match.groupValues[2].toDoubleOrNull()
              }
            }
          }
        }

        items += MediaItem(
          id = id,
          uriString = uri.toString(),
          displayName = name,
          folderName = folder,
          isVideo = isVideo,
          dateAddedSec = dateSec,
          sizeBytes = size,
          width = width,
          height = height,
          latitude = lat,
          longitude = lng,
          addressHint = addrHint,
        )
      }
    }
    return items
  }

  suspend fun loadThumbnailBitmap(
    context: Context,
    uriString: String,
    isVideo: Boolean,
    sizePx: Int = 320,
  ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
    val uri = Uri.parse(uriString)
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        return@withContext context.contentResolver.loadThumbnail(uri, android.util.Size(sizePx, sizePx), null)
      }
    }
    if (isVideo) {
      runCatching {
        val mmr = android.media.MediaMetadataRetriever()
        mmr.setDataSource(context, uri)
        val frame = mmr.getFrameAtTime(0L)
        mmr.release()
        return@withContext frame
      }
    } else {
      runCatching {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
          android.graphics.BitmapFactory.decodeStream(it, null, opts)
        }
        var sample = 1
        while (opts.outWidth / sample > sizePx || opts.outHeight / sample > sizePx) sample *= 2
        val loadOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use {
          return@withContext android.graphics.BitmapFactory.decodeStream(it, null, loadOpts)
        }
      }
    }
    null
  }

  suspend fun deleteMedia(context: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      context.contentResolver.delete(Uri.parse(uriString), null, null) > 0
    }.getOrDefault(false)
  }

  suspend fun deleteMediaBatch(context: Context, items: List<MediaItem>): DeleteBatchResult =
    withContext(Dispatchers.IO) {
      val deletedUris = mutableSetOf<String>()
      val needsConsent = mutableListOf<MediaItem>()
      var fallbackApi29Sender: IntentSender? = null

      for (item in items) {
        val uri = Uri.parse(item.uriString)
        var deletedRows = 0
        var securityDenied = false
        try {
          deletedRows = context.contentResolver.delete(uri, null, null)
        } catch (se: SecurityException) {
          securityDenied = true
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException && fallbackApi29Sender == null) {
            fallbackApi29Sender = se.userAction.actionIntent.intentSender
          }
        } catch (_: Throwable) {
          // Check existence below before deciding whether item is gone or still present.
        }

        if (deletedRows > 0) {
          deletedUris += item.uriString
        } else {
          val stillExists = if (securityDenied) {
            true
          } else {
            runCatching {
              context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                ?.use { it.moveToFirst() } ?: false
            }.getOrDefault(false)
          }
          if (stillExists) {
            needsConsent += item
          } else {
            // File was already removed on disk; prune stale UI entry.
            deletedUris += item.uriString
          }
        }
      }

      val sender = if (needsConsent.isNotEmpty()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          runCatching {
            MediaStore.createDeleteRequest(
              context.contentResolver,
              needsConsent.map { Uri.parse(it.uriString) },
            ).intentSender
          }.getOrNull()
        } else {
          fallbackApi29Sender
        }
      } else {
        null
      }

      DeleteBatchResult(
        deletedUris = deletedUris,
        systemConsentIntentSender = sender,
        pendingItems = needsConsent,
      )
    }
}
