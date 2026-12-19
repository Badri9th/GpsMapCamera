package com.fieldcam.gpsmapcamera.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.data.MediaRepository
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.StampPosition
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.stamp.PickedVideoMetadata
import com.fieldcam.gpsmapcamera.stamp.StampBitmapRenderer
import com.fieldcam.gpsmapcamera.stamp.VideoStampProcessor
import com.fieldcam.gpsmapcamera.ui.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class StampLocSource(val label: String) {
  CURRENT_GPS("Current GPS"),
  MEDIA_META("Media Tag"),
  SAVED("Saved Spot"),
  CUSTOM("Custom"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGpsStampScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
  onOpenGallery: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val settings by viewModel.settings.collectAsState()
  val liveLoc by viewModel.liveLocation.collectAsState()
  val currentResolved by viewModel.resolvedLocation.collectAsState()
  val weather by viewModel.weather.collectAsState()
  val sensors by viewModel.sensors.collectAsState()
  val savedLocations by viewModel.savedLocations.collectAsState()

  val pickedUris = remember { mutableStateListOf<Uri>() }
  var selectedPreviewIndex by remember { mutableIntStateOf(0) }
  val currentPreviewUri = pickedUris.getOrNull(selectedPreviewIndex)
  val currentIsVideo = remember(currentPreviewUri) {
    currentPreviewUri?.let { VideoStampProcessor.isVideoUri(context, it) } ?: false
  }

  var photoMeta by remember { mutableStateOf<StampBitmapRenderer.PickedPhotoMetadata?>(null) }
  var videoMeta by remember { mutableStateOf<PickedVideoMetadata?>(null) }
  var mediaResolvedLoc by remember { mutableStateOf<ResolvedStampLocation?>(null) }

  var locSource by remember { mutableStateOf(StampLocSource.CURRENT_GPS) }
  var selectedSavedId by remember { mutableStateOf<String?>(savedLocations.firstOrNull()?.id) }
  var customLatText by remember { mutableStateOf("") }
  var customLngText by remember { mutableStateOf("") }
  var customShortText by remember { mutableStateOf("Custom Location") }
  var customFullText by remember { mutableStateOf("") }
  var customResolved by remember { mutableStateOf<ResolvedStampLocation?>(null) }

  var useCustomDateTime by remember { mutableStateOf(false) }
  var customTimestampMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var noteText by remember { mutableStateOf(settings.stampConfig.noteText) }
  var selectedTemplate by remember { mutableStateOf(settings.stampConfig.template) }
  var selectedPosition by remember { mutableStateOf(settings.stampConfig.position) }
  var stampScalePercent by remember { mutableIntStateOf(settings.stampConfig.stampScalePercent) }
  var scaleText by remember { mutableStateOf(settings.stampConfig.stampScalePercent.toString()) }

  var isSaving by remember { mutableStateOf(false) }
  var saveProgressText by remember { mutableStateOf<String?>(null) }
  var videoTranscodePct by remember { mutableIntStateOf(0) }
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val multiMediaPicker = rememberLauncherForActivityResult(
    ActivityResultContracts.PickMultipleVisualMedia(30),
  ) { uris ->
    if (uris.isNotEmpty()) {
      pickedUris.clear()
      pickedUris.addAll(uris)
      selectedPreviewIndex = 0
      statusMsg = null
    }
  }

  LaunchedEffect(currentPreviewUri) {
    val uri = currentPreviewUri ?: run {
      photoMeta = null
      videoMeta = null
      mediaResolvedLoc = null
      return@LaunchedEffect
    }
    val isVid = VideoStampProcessor.isVideoUri(context, uri)
    if (isVid) {
      photoMeta = null
      val vMeta = VideoStampProcessor.readVideoMetadata(context, uri)
      videoMeta = vMeta
      if (vMeta?.latLng != null) {
        mediaResolvedLoc = viewModel.resolveCoordinatesToLocation(vMeta.latLng.first, vMeta.latLng.second)
        if (pickedUris.size == 1) locSource = StampLocSource.MEDIA_META
      } else {
        mediaResolvedLoc = null
        if (locSource == StampLocSource.MEDIA_META) locSource = StampLocSource.CURRENT_GPS
      }
      if (!useCustomDateTime && vMeta?.timestampMs != null) {
        customTimestampMs = vMeta.timestampMs
      }
    } else {
      videoMeta = null
      val pMeta = StampBitmapRenderer.readPhotoMetadata(context, uri)
      photoMeta = pMeta
      if (pMeta?.exifLatLng != null) {
        mediaResolvedLoc = viewModel.resolveCoordinatesToLocation(pMeta.exifLatLng.first, pMeta.exifLatLng.second)
        if (pickedUris.size == 1) locSource = StampLocSource.MEDIA_META
      } else {
        mediaResolvedLoc = null
        if (locSource == StampLocSource.MEDIA_META) locSource = StampLocSource.CURRENT_GPS
      }
      if (!useCustomDateTime && pMeta?.exifTimestampMs != null) {
        customTimestampMs = pMeta.exifTimestampMs
      }
    }
    if (customLatText.isBlank() && currentResolved.latitude != 0.0) {
      customLatText = String.format(Locale.US, "%.6f", currentResolved.latitude)
      customLngText = String.format(Locale.US, "%.6f", currentResolved.longitude)
      customShortText = currentResolved.shortAddress
      customFullText = currentResolved.fullAddress
    }
  }

  val activeResolvedLoc: ResolvedStampLocation = remember(
    locSource,
    currentResolved,
    mediaResolvedLoc,
    savedLocations,
    selectedSavedId,
    customResolved,
    customLatText,
    customLngText,
    customShortText,
    customFullText,
  ) {
    when (locSource) {
      StampLocSource.CURRENT_GPS -> currentResolved
      StampLocSource.MEDIA_META -> mediaResolvedLoc ?: currentResolved
      StampLocSource.SAVED -> {
        val m = savedLocations.firstOrNull { it.id == selectedSavedId } ?: savedLocations.firstOrNull()
        if (m != null) {
          val shortAddr = listOf(m.city, m.state, m.country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { m.title }
          val fullAddr = listOf(m.line1Address, m.city, m.state, m.pincode, m.country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { m.title }
          ResolvedStampLocation(
            latitude = m.latitude,
            longitude = m.longitude,
            fullAddress = fullAddr,
            shortAddress = shortAddr,
            city = m.city,
            state = m.state,
            country = m.country,
            countryCode = currentResolved.countryCode,
            isManualInRange = true,
            manualTitle = m.title,
          )
        } else currentResolved
      }
      StampLocSource.CUSTOM -> {
        val lat = customLatText.toDoubleOrNull() ?: currentResolved.latitude
        val lng = customLngText.toDoubleOrNull() ?: currentResolved.longitude
        val base = customResolved
        ResolvedStampLocation(
          latitude = lat,
          longitude = lng,
          fullAddress = customFullText.ifBlank {
            base?.fullAddress ?: CoordinateConverter.formatCoordinates(lat, lng, CoordinateFormat.DECIMAL)
          },
          shortAddress = customShortText.ifBlank { base?.shortAddress ?: "Custom GPS Location" },
          city = base?.city ?: "",
          state = base?.state ?: "",
          country = base?.country ?: "",
          countryCode = base?.countryCode ?: "",
        )
      }
    }
  }

  val activeTimestampMs = remember(useCustomDateTime, customTimestampMs) {
    if (useCustomDateTime) customTimestampMs else System.currentTimeMillis()
  }

  val activeStampConfig = remember(settings.stampConfig, noteText, selectedTemplate, selectedPosition, stampScalePercent) {
    settings.stampConfig.copy(
      noteText = noteText,
      showNote = noteText.isNotBlank(),
      template = selectedTemplate,
      position = selectedPosition,
      stampScalePercent = stampScalePercent.coerceIn(50, 180),
    )
  }

  val previewBitmap by produceState<Bitmap?>(
    initialValue = null,
    key1 = currentPreviewUri,
    key2 = activeStampConfig,
    key3 = Triple(activeResolvedLoc, activeTimestampMs, weather),
  ) {
    val uri = currentPreviewUri ?: run {
      value = null
      return@produceState
    }
    value = if (VideoStampProcessor.isVideoUri(context, uri)) {
      VideoStampProcessor.renderVideoStampPreview(
        context = context,
        sourceUri = uri,
        config = activeStampConfig,
        resolvedLoc = activeResolvedLoc,
        timestampMs = activeTimestampMs,
        live = liveLoc,
        weather = weather,
        sensors = sensors,
      )
    } else {
      StampBitmapRenderer.renderGalleryStampPreview(
        context = context,
        sourceUri = uri,
        config = activeStampConfig,
        resolvedLoc = activeResolvedLoc,
        timestampMs = activeTimestampMs,
        live = liveLoc,
        weather = weather,
        sensors = sensors,
      )
    }
  }

  fun runBatchStamp(andShare: Boolean) {
    if (pickedUris.isEmpty() || isSaving) return
    val urisSnapshot = pickedUris.toList()
    isSaving = true
    videoTranscodePct = 0
    statusMsg = null
    scope.launch {
      val savedUris = ArrayList<Uri>()
      var hadPhoto = false
      var hadVideo = false

      for ((idx, uri) in urisSnapshot.withIndex()) {
        val isVid = VideoStampProcessor.isVideoUri(context, uri)
        if (isVid) {
          hadVideo = true
          saveProgressText = "Stamping video ${idx + 1} / ${urisSnapshot.size}…"
        } else {
          hadPhoto = true
          saveProgressText = "Stamping photo ${idx + 1} / ${urisSnapshot.size}…"
        }

        val perItemLoc = if (locSource == StampLocSource.MEDIA_META) {
          val coords = if (isVid) {
            VideoStampProcessor.readVideoMetadata(context, uri)?.latLng
          } else {
            StampBitmapRenderer.readPhotoMetadata(context, uri)?.exifLatLng
          }
          if (coords != null) {
            viewModel.resolveCoordinatesToLocation(coords.first, coords.second)
          } else {
            activeResolvedLoc
          }
        } else {
          activeResolvedLoc
        }

        val saved = if (isVid) {
          videoTranscodePct = 0
          viewModel.stampGalleryVideo(uri, activeStampConfig, perItemLoc, activeTimestampMs) { pct ->
            videoTranscodePct = pct
            saveProgressText = "Encoding video ${idx + 1} / ${urisSnapshot.size} ($pct%)…"
          }
        } else {
          viewModel.stampGalleryPhoto(uri, activeStampConfig, perItemLoc, activeTimestampMs)
        }
        if (saved != null) savedUris += saved
      }

      isSaving = false
      saveProgressText = null
      videoTranscodePct = 0
      if (savedUris.isNotEmpty()) {
        statusMsg = "Saved ${savedUris.size} GPS-stamped file(s)!"
        if (andShare) {
          val mime = when {
            hadPhoto && hadVideo -> "*/*"
            hadVideo -> "video/mp4"
            else -> "image/jpeg"
          }
          val shareIntent = if (savedUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
              type = mime
              putExtra(Intent.EXTRA_STREAM, savedUris.first())
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
              type = mime
              putParcelableArrayListExtra(Intent.EXTRA_STREAM, savedUris)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          }
          context.startActivity(Intent.createChooser(shareIntent, "Share ${savedUris.size} Stamped Media"))
        } else {
          onOpenGallery()
        }
      } else {
        statusMsg = "Failed to stamp selected item(s)."
      }
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
        ),
        title = {
          Column {
            Text("Add GPS Stamp", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
              "Stamp existing Photos & Videos",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = onOpenGallery) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = "Open Gallery Preview")
          }
        },
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          saveProgressText?.let { prog ->
            Text(
              text = prog,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
              style = MaterialTheme.typography.bodySmall,
            )
            if (videoTranscodePct > 0) {
              LinearProgressIndicator(
                progress = { (videoTranscodePct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
          }
          statusMsg?.let { msg ->
            Text(
              text = msg,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val countLabel = if (pickedUris.size > 1) " (${pickedUris.size})" else ""
            Button(
              enabled = !isSaving && pickedUris.isNotEmpty(),
              onClick = { runBatchStamp(andShare = false) },
              modifier = Modifier.weight(1f),
            ) {
              if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              } else {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text("Save$countLabel")
            }

            OutlinedButton(
              enabled = !isSaving && pickedUris.isNotEmpty(),
              onClick = { runBatchStamp(andShare = true) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save & Share$countLabel")
            }
          }
        }
      }
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Card 1: Media Selector & Live Preview (Photos & Videos)
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (pickedUris.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(52.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.AddPhotoAlternate,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(28.dp),
                    )
                  }
                }
                Text("Select Photos or Videos", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                  "Choose single or multiple photos & MP4 videos from Gallery to preview and burn live GPS stamps.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            // Live Stamped Preview
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 300.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black),
              contentAlignment = Alignment.Center,
            ) {
              if (previewBitmap != null) {
                Image(
                  bitmap = previewBitmap!!.asImageBitmap(),
                  contentDescription = "Stamped Preview",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth(),
                )
              } else {
                CircularProgressIndicator(color = Color.White)
              }

              // Corner Media Spec Badge
              val badgeText = if (currentIsVideo) {
                val dur = VideoStampProcessor.formatDuration(videoMeta?.durationMs ?: 0L)
                val dim = videoMeta?.let { "${it.width}×${it.height}" } ?: "Video"
                "VIDEO • $dur • $dim"
              } else {
                photoMeta?.let { "PHOTO • ${it.width}×${it.height}" } ?: "PHOTO"
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  if (currentIsVideo) {
                    Icon(Icons.Default.Videocam, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                  }
                  Text(badgeText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
              }

              if (pickedUris.size > 1) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                ) {
                  Text(
                    text = "${selectedPreviewIndex + 1} / ${pickedUris.size}",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }

            // Multi-Media Thumbnail Strip
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              itemsIndexed(pickedUris) { idx, uri ->
                val isActive = idx == selectedPreviewIndex
                val isVid = VideoStampProcessor.isVideoUri(context, uri)
                val thumbBmp by produceState<Bitmap?>(initialValue = null, key1 = uri, key2 = isVid) {
                  value = MediaRepository.loadThumbnailBitmap(context, uri.toString(), isVid, 160)
                }
                Box(
                  modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                      width = if (isActive) 2.5.dp else 1.dp,
                      color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                      shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { selectedPreviewIndex = idx },
                ) {
                  if (thumbBmp != null) {
                    Image(
                      bitmap = thumbBmp!!.asImageBitmap(),
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  if (isVid) {
                    Icon(
                      Icons.Default.PlayCircleFilled,
                      contentDescription = "Video",
                      tint = Color.White.copy(alpha = 0.9f),
                      modifier = Modifier.align(Alignment.Center).size(24.dp),
                    )
                  }
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(3.dp)
                      .size(18.dp)
                      .clip(CircleShape)
                      .background(Color.Black.copy(alpha = 0.72f))
                      .clickable {
                        pickedUris.removeAt(idx)
                        if (selectedPreviewIndex >= pickedUris.size) {
                          selectedPreviewIndex = (pickedUris.size - 1).coerceAtLeast(0)
                        }
                      },
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                multiMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
              },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (pickedUris.isEmpty()) "Pick Photos & Videos" else "Change Selection", fontSize = 12.sp)
            }
            OutlinedButton(
              onClick = {
                multiMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
              },
            ) {
              Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(4.dp))
              Text("Videos", fontSize = 12.sp)
            }
          }
        }
      }

      // Card 2: Location Source
      StampSectionCard(
        title = "Location on Stamp",
        subtitle = activeResolvedLoc.shortAddress.ifBlank { "Live GPS Coordinates" },
        icon = Icons.Default.LocationOn,
      ) {
        val hasMetaLoc = if (currentIsVideo) videoMeta?.latLng != null else photoMeta?.exifLatLng != null
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            StampLocSource.entries.forEach { src ->
              val enabled = when (src) {
                StampLocSource.MEDIA_META -> hasMetaLoc
                StampLocSource.SAVED -> savedLocations.isNotEmpty()
                else -> true
              }
              val active = locSource == src
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(9.dp))
                  .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                  .clickable(enabled = enabled) { locSource = src }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = src.label,
                  color = when {
                    active -> MaterialTheme.colorScheme.onPrimary
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  fontSize = 11.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                )
              }
            }
          }
        }

        if (locSource == StampLocSource.SAVED && savedLocations.isNotEmpty()) {
          val activeSaved = savedLocations.firstOrNull { it.id == selectedSavedId } ?: savedLocations.first()
          StampDropdownField(
            label = "Saved Site Location",
            leadingIcon = Icons.Default.Bookmark,
            selectedText = activeSaved.title,
            options = savedLocations,
            optionLabel = { it.title },
            optionDetail = { it.city.ifBlank { it.line1Address } },
            isSelected = { it.id == activeSaved.id },
            onSelect = { selectedSavedId = it.id },
          )
        }

        if (locSource == StampLocSource.CUSTOM) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = customLatText,
              onValueChange = { customLatText = it },
              label = { Text("Latitude") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = customLngText,
              onValueChange = { customLngText = it },
              label = { Text("Longitude") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = customShortText,
              onValueChange = { customShortText = it },
              label = { Text("Title / City") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = {
              val lat = customLatText.toDoubleOrNull()
              val lng = customLngText.toDoubleOrNull()
              if (lat != null && lng != null) {
                scope.launch {
                  val res = viewModel.resolveCoordinatesToLocation(lat, lng)
                  customResolved = res
                  customShortText = res.shortAddress
                  customFullText = res.fullAddress
                }
              }
            }) {
              Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Lookup", fontSize = 12.sp)
            }
          }
          OutlinedTextField(
            value = customFullText,
            onValueChange = { customFullText = it },
            label = { Text("Full Address Line") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      // Card 3: Date & Time
      val activeDateLabel = remember(activeTimestampMs) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(activeTimestampMs))
      }
      StampSectionCard(
        title = "Date & Time",
        subtitle = if (useCustomDateTime) "Custom: $activeDateLabel" else "Using Current Date & Time",
        icon = Icons.Default.Schedule,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(false to "Current Time", true to "Custom Date & Time").forEach { (isCustom, text) ->
              val active = useCustomDateTime == isCustom
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(9.dp))
                  .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                  .clickable { useCustomDateTime = isCustom }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = text,
                  color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                )
              }
            }
          }
        }

        if (useCustomDateTime) {
          val dateLabel = remember(customTimestampMs) {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(customTimestampMs))
          }
          val timeLabel = remember(customTimestampMs, settings.stampConfig.use24Hour) {
            SimpleDateFormat(
              if (settings.stampConfig.use24Hour) "HH:mm" else "hh:mm a",
              Locale.getDefault(),
            ).format(Date(customTimestampMs))
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  val cal = Calendar.getInstance().apply { timeInMillis = customTimestampMs }
                  DatePickerDialog(
                    context,
                    { _, y, m, d ->
                      cal.set(Calendar.YEAR, y)
                      cal.set(Calendar.MONTH, m)
                      cal.set(Calendar.DAY_OF_MONTH, d)
                      customTimestampMs = cal.timeInMillis
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                  ).show()
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(dateLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  val cal = Calendar.getInstance().apply { timeInMillis = customTimestampMs }
                  TimePickerDialog(
                    context,
                    { _, hr, min ->
                      cal.set(Calendar.HOUR_OF_DAY, hr)
                      cal.set(Calendar.MINUTE, min)
                      cal.set(Calendar.SECOND, 0)
                      customTimestampMs = cal.timeInMillis
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    settings.stampConfig.use24Hour,
                  ).show()
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(timeLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
            }
          }
        }
      }

      // Card 4: Stamp Template, Position, Scale & Note
      StampSectionCard(
        title = "Template, Size & Note",
        subtitle = "${selectedTemplate.displayName.replace(" Template", "")} • ${selectedPosition.label} • $stampScalePercent%",
        icon = Icons.Default.Style,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StampDropdownField(
            label = "Template",
            selectedText = selectedTemplate.displayName.replace(" Template", ""),
            options = StampTemplateType.entries,
            optionLabel = { it.displayName.replace(" Template", "") },
            isSelected = { it == selectedTemplate },
            onSelect = { selectedTemplate = it },
            modifier = Modifier.weight(1.15f),
          )
          StampDropdownField(
            label = "Position",
            selectedText = selectedPosition.label,
            options = StampPosition.entries,
            optionLabel = { it.label },
            isSelected = { it == selectedPosition },
            onSelect = { selectedPosition = it },
            modifier = Modifier.weight(0.85f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Stamp Scale / Size", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "$stampScalePercent%",
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(75, 100, 125, 150).forEach { pct ->
              val active = stampScalePercent == pct
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                  .clickable {
                    stampScalePercent = pct
                    scaleText = pct.toString()
                  }
                  .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "$pct%",
                  color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Slider(
            value = stampScalePercent.coerceIn(50, 180).toFloat(),
            onValueChange = { v ->
              val pct = v.toInt().coerceIn(50, 180)
              stampScalePercent = pct
              scaleText = pct.toString()
            },
            valueRange = 50f..180f,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = scaleText,
            onValueChange = { raw ->
              val digits = raw.filter { it.isDigit() }.take(3)
              scaleText = digits
              val parsed = digits.toIntOrNull()
              if (parsed != null && parsed in 50..180) {
                stampScalePercent = parsed
              }
            },
            label = { Text("%") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(74.dp),
          )
        }

        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text("Note / Project Tag on Stamp (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun StampSectionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      content()
    }
  }
}

@Composable
private fun <T> StampDropdownField(
  label: String,
  selectedText: String,
  options: List<T>,
  optionLabel: (T) -> String,
  isSelected: (T) -> Boolean,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  optionDetail: ((T) -> String)? = null,
) {
  var expanded by remember { mutableStateOf(false) }
  var triggerWidthPx by remember { mutableIntStateOf(0) }
  val density = LocalDensity.current
  val chevronRot by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = tween(durationMillis = 180),
    label = "stampDropdownChevron",
  )

  Box(
    modifier = modifier.onGloballyPositioned { coords ->
      triggerWidthPx = coords.size.width
    },
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(
        width = if (expanded) 1.5.dp else 1.dp,
        color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
      ),
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable { expanded = true },
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (leadingIcon != null) {
          Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.size(30.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = selectedText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = CircleShape,
          color = if (expanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(24.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.KeyboardArrowDown,
              contentDescription = "Select $label",
              tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp).rotate(chevronRot),
            )
          }
        }
      }
    }

    val menuMinWidth = with(density) { triggerWidthPx.toDp() }.coerceAtLeast(190.dp)
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      shape = RoundedCornerShape(16.dp),
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      tonalElevation = 8.dp,
      shadowElevation = 12.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
      modifier = Modifier.widthIn(min = menuMinWidth),
    ) {
      options.forEach { opt ->
        val checked = isSelected(opt)
        val detail = optionDetail?.invoke(opt)
        DropdownMenuItem(
          modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent),
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = optionLabel(opt),
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
              )
              if (!detail.isNullOrBlank()) {
                Text(
                  text = detail,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          trailingIcon = if (checked) {
            {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          } else null,
          onClick = {
            expanded = false
            onSelect(opt)
          },
        )
      }
    }
  }
}
