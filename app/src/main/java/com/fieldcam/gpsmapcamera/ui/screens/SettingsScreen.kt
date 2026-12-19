package com.fieldcam.gpsmapcamera.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.fieldcam.gpsmapcamera.BuildConfig
import com.fieldcam.gpsmapcamera.data.AppUpdateManager
import com.fieldcam.gpsmapcamera.data.CameraCapabilitiesHelper
import com.fieldcam.gpsmapcamera.data.DeviceCameraSpecs
import com.fieldcam.gpsmapcamera.data.FileNameBuilder
import com.fieldcam.gpsmapcamera.model.CameraAspectRatio
import com.fieldcam.gpsmapcamera.model.NotePreset
import com.fieldcam.gpsmapcamera.model.PhotoQuality
import com.fieldcam.gpsmapcamera.model.ThemeMode
import com.fieldcam.gpsmapcamera.model.TouchAction
import com.fieldcam.gpsmapcamera.model.VideoQualityOption
import com.fieldcam.gpsmapcamera.model.VolumeButtonAction
import com.fieldcam.gpsmapcamera.ui.MainViewModel
import java.io.File
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsState()
  val resolvedLoc by viewModel.resolvedLocation.collectAsState()
  val notes by viewModel.notes.collectAsState()
  val updateState by viewModel.updateState.collectAsState()

  var pendingApkInstallFile by remember { mutableStateOf<File?>(null) }
  val unknownAppsLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) {
    val file = pendingApkInstallFile
    if (file != null && file.exists() && AppUpdateManager.canInstallPackages(context)) {
      pendingApkInstallFile = null
      context.startActivity(AppUpdateManager.buildInstallApkIntent(context, file))
    }
  }

  var inspectFrontLens by remember { mutableStateOf(false) }
  val cameraSpecs by produceState<DeviceCameraSpecs?>(initialValue = null, key1 = inspectFrontLens) {
    value = CameraCapabilitiesHelper.queryDeviceCameraSpecs(context, inspectFrontLens)
  }

  var newFolderName by remember { mutableStateOf("") }
  var newProfileName by remember { mutableStateOf("") }
  var newNoteTitle by remember { mutableStateOf("") }
  var newNoteBody by remember { mutableStateOf("") }

  var expandCameraMedia by remember { mutableStateOf(true) }
  var expandCaptureControls by remember { mutableStateOf(false) }
  var expandProjectsFolders by remember { mutableStateOf(false) }
  var expandFileNaming by remember { mutableStateOf(false) }
  var expandNotePresets by remember { mutableStateOf(false) }
  var expandAppearanceGuide by remember { mutableStateOf(false) }
  var expandAppUpdates by remember { mutableStateOf(updateState.availableUpdate != null) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
        ),
        title = {
          Column {
            Text("Settings", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
              "Camera • Storage • Naming • Updates",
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
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.padding(end = 12.dp),
          ) {
            Text(
              text = "v${BuildConfig.VERSION_NAME}",
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Group 1: Camera Hardware, Resolution, Quality & FPS
      item {
        val fpsText = if (settings.videoFps == 0) "Auto" else "${settings.videoFps} FPS"
        val resText = if (inspectFrontLens) settings.frontPhotoResolutionKey else settings.backPhotoResolutionKey
        SettingsGroupCard(
          title = "Camera, Resolution & Quality",
          subtitle = "${settings.aspectRatio.label} • ${if (resText == "AUTO") "Auto Res" else resText} • ${settings.videoQuality.label} @ $fpsText • ${settings.effectiveJpegQuality}%",
          icon = Icons.Default.CameraAlt,
          expanded = expandCameraMedia,
          onToggle = { expandCameraMedia = !expandCameraMedia },
        ) {
          // Segmented Back / Front Camera Pill Bar
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              listOf(false to "Back Camera", true to "Front Camera").forEach { (front, text) ->
                val active = inspectFrontLens == front
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { inspectFrontLens = front }
                    .padding(vertical = 8.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = text,
                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }

          val specs = cameraSpecs
          if (specs == null) {
            Text(
              "Inspecting device camera hardware specs…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = "${specs.lensLabel.uppercase(Locale.US)} HARDWARE CAPACITY",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Photo up to ${specs.maxPhotoSummary}  •  Video ${specs.maxVideoSummary} (${specs.maxFpsSummary})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }

            val filteredResolutions = remember(specs, settings.aspectRatio) {
              CameraCapabilitiesHelper.filterResolutionsForAspect(specs.photoResolutions, settings.aspectRatio)
            }
            val activePhotoKey = if (inspectFrontLens) {
              settings.frontPhotoResolutionKey
            } else {
              settings.backPhotoResolutionKey
            }
            val selectedResOption = filteredResolutions.firstOrNull { it.key == activePhotoKey }
              ?: filteredResolutions.first()

            SectionOverline("Photo Format & Resolution")
            SettingDropdownField(
              label = "Photo Aspect Ratio",
              leadingIcon = Icons.Default.AspectRatio,
              selectedText = when (settings.aspectRatio) {
                CameraAspectRatio.RATIO_4_3 -> "4:3 (Standard)"
                CameraAspectRatio.RATIO_16_9 -> "16:9 (Widescreen)"
                CameraAspectRatio.RATIO_1_1 -> "1:1 (Square)"
              },
              options = CameraAspectRatio.entries,
              optionLabel = { ar ->
                when (ar) {
                  CameraAspectRatio.RATIO_4_3 -> "4:3 (Standard)"
                  CameraAspectRatio.RATIO_16_9 -> "16:9 (Widescreen)"
                  CameraAspectRatio.RATIO_1_1 -> "1:1 (Square)"
                }
              },
              optionDetail = { ar ->
                when (ar) {
                  CameraAspectRatio.RATIO_4_3 -> "Full 4:3 sensor frame"
                  CameraAspectRatio.RATIO_16_9 -> "Wide HD / 4K framing"
                  CameraAspectRatio.RATIO_1_1 -> "Balanced square frame"
                }
              },
              isSelected = { it == settings.aspectRatio },
              onSelect = { newRatio ->
                val newList = CameraCapabilitiesHelper.filterResolutionsForAspect(specs.photoResolutions, newRatio)
                viewModel.updateSettings { cur ->
                  val backOk = newList.any { it.key == cur.backPhotoResolutionKey }
                  val frontOk = newList.any { it.key == cur.frontPhotoResolutionKey }
                  cur.copy(
                    aspectRatio = newRatio,
                    backPhotoResolutionKey = if (backOk) cur.backPhotoResolutionKey else "AUTO",
                    frontPhotoResolutionKey = if (frontOk) cur.frontPhotoResolutionKey else "AUTO",
                  )
                }
              },
            )

            SettingDropdownField(
              label = "Photo Resolution (${specs.lensLabel})",
              leadingIcon = Icons.Default.PhotoSizeSelectLarge,
              selectedText = selectedResOption.label,
              options = filteredResolutions,
              optionLabel = { it.label },
              optionDetail = { opt ->
                if (opt.key == "AUTO") "Default • Best camera hardware capacity" else "Aspect ${opt.detail}"
              },
              isSelected = { it.key == selectedResOption.key },
              onSelect = { chosen ->
                viewModel.updateSettings { cur ->
                  if (inspectFrontLens) cur.copy(frontPhotoResolutionKey = chosen.key)
                  else cur.copy(backPhotoResolutionKey = chosen.key)
                }
              },
            )

            val supportedQualities = specs.videoQualities.ifEmpty { VideoQualityOption.entries }
            val effectiveVideoQuality = if (settings.videoQuality in supportedQualities) {
              settings.videoQuality
            } else {
              supportedQualities.first()
            }
            val supportedFps = specs.supportedFpsFor(effectiveVideoQuality)
            val effectiveFps = if (settings.videoFps in supportedFps) settings.videoFps else 0

            SectionOverline("Video Resolution & Frame Rate")
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SettingDropdownField(
                label = "Video Quality",
                selectedText = effectiveVideoQuality.label,
                options = supportedQualities,
                optionLabel = { it.label },
                isSelected = { it == effectiveVideoQuality },
                onSelect = { vq ->
                  val allowedFps = specs.supportedFpsFor(vq)
                  viewModel.updateSettings { cur ->
                    val clampedFps = if (cur.videoFps in allowedFps) cur.videoFps else 0
                    cur.copy(videoQuality = vq, videoFps = clampedFps)
                  }
                },
                modifier = Modifier.weight(1f),
              )

              SettingDropdownField(
                label = "Frame Rate",
                selectedText = if (effectiveFps == 0) "Auto FPS" else "$effectiveFps FPS",
                options = supportedFps,
                optionLabel = { fps -> if (fps == 0) "Auto FPS" else "$fps FPS" },
                optionDetail = { fps -> if (fps == 0) "Adaptive sensor frame rate" else "Fixed / capped target" },
                isSelected = { it == effectiveFps },
                onSelect = { fps ->
                  viewModel.updateSettings { it.copy(videoFps = fps) }
                },
                modifier = Modifier.weight(1f),
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(
                Icons.Default.HighQuality,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text("Photo JPEG Quality", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "${settings.effectiveJpegQuality}%",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
              )
            }
          }
          Text(
            "95% gives visually identical photos at ~2× smaller file size; 100% disables JPEG loss.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              PhotoQuality.entries.forEach { pq ->
                val active = settings.effectiveJpegQuality == pq.jpegQuality
                val shortLabel = when (pq) {
                  PhotoQuality.MAX -> "100%"
                  PhotoQuality.HIGH -> "95%"
                  PhotoQuality.MEDIUM -> "78%"
                  PhotoQuality.LOW -> "55%"
                }
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable {
                      viewModel.updateSettings {
                        it.copy(photoQuality = pq, customJpegQuality = pq.jpegQuality)
                      }
                    }
                    .padding(vertical = 7.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = shortLabel,
                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }
          Slider(
            value = settings.effectiveJpegQuality.toFloat(),
            onValueChange = { v ->
              val pct = v.toInt().coerceIn(50, 100)
              val matched = PhotoQuality.entries.minByOrNull { kotlin.math.abs(it.jpegQuality - pct) } ?: PhotoQuality.HIGH
              viewModel.updateSettings {
                it.copy(photoQuality = matched, customJpegQuality = pct)
              }
            },
            valueRange = 50f..100f,
          )
        }
      }

      // Group 2: Capture Controls & Behavior
      item {
        val enabledCount = listOf(
          settings.saveOriginalPhoto,
          settings.mirrorFrontCamera,
          settings.showCameraLevel,
          settings.askNoteAfterCapture,
          settings.quickShareAfterCapture,
        ).count { it }
        SettingsGroupCard(
          title = "Capture Controls & Behavior",
          subtitle = "Tap: ${settings.touchAction.label} • Vol: ${settings.volumeButtonAction.label} • $enabledCount/5 on",
          icon = Icons.Default.Tune,
          expanded = expandCaptureControls,
          onToggle = { expandCaptureControls = !expandCaptureControls },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SettingDropdownField(
              label = "Screen Tap",
              selectedText = settings.touchAction.label,
              options = TouchAction.entries,
              optionLabel = { it.label },
              isSelected = { it == settings.touchAction },
              onSelect = { ta -> viewModel.updateSettings { it.copy(touchAction = ta) } },
              modifier = Modifier.weight(1f),
            )
            SettingDropdownField(
              label = "Volume Key",
              selectedText = settings.volumeButtonAction.label,
              options = VolumeButtonAction.entries,
              optionLabel = { it.label },
              isSelected = { it == settings.volumeButtonAction },
              onSelect = { va -> viewModel.updateSettings { it.copy(volumeButtonAction = va) } },
              modifier = Modifier.weight(1f),
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          SettingSwitchRow(
            title = "Save Original Unstamped Photo",
            subtitle = "Also keep a clean copy without GPS stamp",
            checked = settings.saveOriginalPhoto,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(saveOriginalPhoto = v) } },
          )
          SettingSwitchRow(
            title = "Mirror Front Camera",
            subtitle = "Flip selfie captures horizontally like preview",
            checked = settings.mirrorFrontCamera,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(mirrorFrontCamera = v) } },
          )
          SettingSwitchRow(
            title = "Show Camera Horizon Level",
            subtitle = "Display tilt alignment indicator on viewfinder",
            checked = settings.showCameraLevel,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(showCameraLevel = v) } },
          )
          SettingSwitchRow(
            title = "Ask for Note After Every Photo",
            subtitle = "Prompt for a field note right after shooting",
            checked = settings.askNoteAfterCapture,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(askNoteAfterCapture = v) } },
          )
          SettingSwitchRow(
            title = "Quick Share After Capture",
            subtitle = "Open share sheet immediately once saved",
            checked = settings.quickShareAfterCapture,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(quickShareAfterCapture = v) } },
          )
        }
      }

      // Group 3: Project Profiles & Folders
      item {
        val activeProf = settings.projectProfiles.firstOrNull { it.id == settings.activeProfileId }?.name ?: "None"
        SettingsGroupCard(
          title = "Project Profiles & Folders",
          subtitle = "Folder: ${settings.activeFolderName} • Profile: $activeProf",
          icon = Icons.Default.Folder,
          expanded = expandProjectsFolders,
          onToggle = { expandProjectsFolders = !expandProjectsFolders },
        ) {
          SectionOverline("One-Tap Site Profiles")
          settings.projectProfiles.forEach { prof ->
            val isActive = settings.activeProfileId == prof.id
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
              } else {
                MaterialTheme.colorScheme.surface
              },
              border = BorderStroke(
                width = 1.dp,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.applyProjectProfile(prof) },
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(prof.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text(
                    "Folder: ${prof.folderName} • Tag: ${prof.reportingTag} • ${prof.template.displayName.replace(" Template", "")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isActive) {
                  Icon(Icons.Default.CheckCircle, contentDescription = "Active Profile", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { viewModel.deleteProjectProfile(prof.id) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete Profile")
                }
              }
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = newProfileName,
              onValueChange = { newProfileName = it },
              label = { Text("Save Current Setup as Profile") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            Button(onClick = {
              if (newProfileName.isNotBlank()) {
                viewModel.saveCurrentAsProfile(newProfileName)
                newProfileName = ""
              }
            }) {
              Text("Save")
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          SectionOverline("Save Folder (Pictures/GPS Map Camera)")
          SettingDropdownField(
            label = "Active Folder",
            leadingIcon = Icons.Default.FolderOpen,
            selectedText = settings.activeFolderName,
            options = settings.customFolders,
            optionLabel = { it },
            isSelected = { it == settings.activeFolderName },
            onSelect = { folder -> viewModel.updateSettings { it.copy(activeFolderName = folder) } },
          )
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = newFolderName,
              onValueChange = { newFolderName = it },
              label = { Text("New Folder Name") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = {
              val clean = newFolderName.trim()
              if (clean.isNotBlank() && clean !in settings.customFolders) {
                viewModel.updateSettings {
                  it.copy(customFolders = it.customFolders + clean, activeFolderName = clean)
                }
                newFolderName = ""
              }
            }) {
              Text("Create")
            }
          }
        }
      }

      // Group 4: Custom File Name Builder
      item {
        val fn = settings.fileNameConfig
        val preview = FileNameBuilder.buildMediaFileName(
          fn, resolvedLoc, settings.stampConfig.noteText, settings.stampConfig.fullPlusCode
        )
        SettingsGroupCard(
          title = "File Naming Rules",
          subtitle = "Preview: $preview.jpg",
          icon = Icons.Default.Description,
          expanded = expandFileNaming,
          onToggle = { expandFileNaming = !expandFileNaming },
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Live Filename Preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("$preview.jpg", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = fn.prefix,
              onValueChange = { v -> viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(prefix = v)) } },
              label = { Text("Prefix") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = fn.suffix,
              onValueChange = { v -> viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(suffix = v)) } },
              label = { Text("Suffix") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          OutlinedTextField(
            value = fn.custom1,
            onValueChange = { v -> viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(custom1 = v)) } },
            label = { Text("Custom Name 1") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          SectionOverline("Filename Token Order")
          fn.tokens.forEachIndexed { idx, token ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Switch(
                checked = token.enabled,
                onCheckedChange = { en ->
                  val list = fn.tokens.toMutableList()
                  list[idx] = token.copy(enabled = en)
                  viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(tokens = list)) }
                },
              )
              Text(token.type.label, modifier = Modifier.weight(1f).padding(start = 8.dp), fontSize = 14.sp)
              IconButton(
                enabled = idx > 0,
                onClick = {
                  val list = fn.tokens.toMutableList()
                  val item = list.removeAt(idx)
                  list.add(idx - 1, item)
                  viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(tokens = list)) }
                },
              ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up")
              }
              IconButton(
                enabled = idx < fn.tokens.lastIndex,
                onClick = {
                  val list = fn.tokens.toMutableList()
                  val item = list.removeAt(idx)
                  list.add(idx + 1, item)
                  viewModel.updateSettings { it.copy(fileNameConfig = fn.copy(tokens = list)) }
                },
              ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down")
              }
            }
          }
        }
      }

      // Group 5: Saved Note / Hashtag Presets
      item {
        SettingsGroupCard(
          title = "Saved Note & Hashtag Presets",
          subtitle = "${notes.size} preset(s) saved • Tap one to apply",
          icon = Icons.Default.EditNote,
          expanded = expandNotePresets,
          onToggle = { expandNotePresets = !expandNotePresets },
        ) {
          notes.forEach { n ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth().clickable {
                viewModel.updateStampConfig { it.copy(noteText = n.content, showNote = true) }
                viewModel.setBanner("Applied note: ${n.title}")
              },
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(n.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text(n.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { viewModel.settingsRepo.deleteNote(n.id) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete Note")
                }
              }
            }
          }
          OutlinedTextField(
            value = newNoteTitle,
            onValueChange = { newNoteTitle = it },
            label = { Text("Note Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = newNoteBody,
            onValueChange = { newNoteBody = it },
            label = { Text("Note / Hashtag Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(onClick = {
            if (newNoteTitle.isNotBlank() || newNoteBody.isNotBlank()) {
              viewModel.settingsRepo.addNote(
                NotePreset(
                  id = UUID.randomUUID().toString(),
                  title = newNoteTitle.ifBlank { "Note" },
                  content = newNoteBody,
                )
              )
              newNoteTitle = ""
              newNoteBody = ""
            }
          }) {
            Text("Add Note Preset")
          }
        }
      }

      // Group 6: Appearance & User Guide
      item {
        SettingsGroupCard(
          title = "App Theme & Quick Guide",
          subtitle = "Theme: ${settings.themeMode.label}",
          icon = Icons.Default.Palette,
          expanded = expandAppearanceGuide,
          onToggle = { expandAppearanceGuide = !expandAppearanceGuide },
        ) {
          SettingDropdownField(
            label = "App Theme",
            leadingIcon = Icons.Default.Palette,
            selectedText = settings.themeMode.label,
            options = ThemeMode.entries,
            optionLabel = { it.label },
            optionDetail = { tm ->
              when (tm) {
                ThemeMode.SYSTEM -> "Follow Android system dark/light theme"
                ThemeMode.LIGHT -> "Crisp daylight interface"
                ThemeMode.DARK -> "Low-glare dark field interface"
              }
            },
            isSelected = { it == settings.themeMode },
            onSelect = { tm -> viewModel.updateSettings { it.copy(themeMode = tm) } },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          SectionOverline("Quick User Guide")
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("• Templates: Tap the live stamp card or Templates icon to switch between 6 templates and 24+ fields.", style = MaterialTheme.typography.bodySmall)
              Text("• Geofenced Locations: Pin sites on the map and either restrict to radius or apply manually anytime.", style = MaterialTheme.typography.bodySmall)
              Text("• Reports: Export branded PDF Photo Reports, Before/After PDFs, Word, Excel, or KML/KMZ files.", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      // Group 7: App Updates & Version (GitHub version.json OTA)
      item {
        val updateAvailable = updateState.availableUpdate
        SettingsGroupCard(
          title = "App Updates & Version",
          subtitle = if (updateAvailable != null) {
            "New v${updateAvailable.versionName} available (Current: v${BuildConfig.VERSION_NAME})"
          } else {
            "Installed v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ${updateState.statusText}"
          },
          icon = Icons.Default.SystemUpdate,
          expanded = expandAppUpdates,
          onToggle = { expandAppUpdates = !expandAppUpdates },
        ) {
          SettingSwitchRow(
            title = "Auto-Check Updates on Launch",
            subtitle = "Checks GitHub version.json when opening the camera",
            checked = settings.autoCheckUpdates,
            onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoCheckUpdates = v) } },
          )

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (updateAvailable != null) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
              MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
              Text(updateState.statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
              if (updateAvailable != null && updateAvailable.releaseNotes.isNotBlank()) {
                Text(
                  "What's New in v${updateAvailable.versionName}: ${updateAvailable.releaseNotes}",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              if (updateState.downloading) {
                val mbDone = String.format(Locale.US, "%.1f MB", updateState.downloadedBytes / (1024f * 1024f))
                val mbTot = if (updateState.totalBytes > 0) {
                  String.format(Locale.US, " / %.1f MB", updateState.totalBytes / (1024f * 1024f))
                } else ""
                LinearProgressIndicator(
                  progress = { (updateState.downloadProgress / 100f).coerceIn(0f, 1f) },
                  modifier = Modifier.fillMaxWidth(),
                )
                Text("Downloading ${updateState.downloadProgress}% ($mbDone$mbTot)", style = MaterialTheme.typography.bodySmall)
              }
              updateState.errorMessage?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              enabled = !updateState.checking && !updateState.downloading,
              onClick = { viewModel.checkForUpdates(manual = true) },
              modifier = Modifier.weight(1f),
            ) {
              Text(if (updateState.checking) "Checking…" else "Check Now")
            }
            if (updateAvailable != null) {
              Button(
                enabled = !updateState.downloading,
                onClick = {
                  viewModel.downloadAndInstallUpdate { apkFile ->
                    if (AppUpdateManager.canInstallPackages(context)) {
                      context.startActivity(AppUpdateManager.buildInstallApkIntent(context, apkFile))
                    } else {
                      pendingApkInstallFile = apkFile
                      unknownAppsLauncher.launch(AppUpdateManager.buildUnknownSourcesSettingsIntent(context))
                    }
                  }
                },
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  when {
                    updateState.downloading -> "Downloading…"
                    updateState.downloadedApkPath != null -> "Install v${updateAvailable.versionName}"
                    else -> "Download & Install"
                  }
                )
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(24.dp)) }
    }
  }
}

@Composable
private fun SectionOverline(text: String) {
  Text(
    text = text.uppercase(Locale.US),
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.6.sp,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun SettingsGroupCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  expanded: Boolean,
  onToggle: () -> Unit,
  content: @Composable () -> Unit,
) {
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = tween(durationMillis = 200),
    label = "groupChevron",
  )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 1.dp,
      color = if (expanded) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
      } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
      },
    ),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggle)
          .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(21.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(30.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.KeyboardArrowDown,
              contentDescription = if (expanded) "Collapse" else "Expand",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier
                .size(18.dp)
                .rotate(chevronRotation),
            )
          }
        }
      }
      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          content()
        }
      }
    }
  }
}

@Composable
private fun <T> SettingDropdownField(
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
    label = "dropdownChevron",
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
        color = if (expanded) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        },
      ),
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable { expanded = true },
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
          color = if (expanded) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.size(26.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.KeyboardArrowDown,
              contentDescription = "Select $label",
              tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier
                .size(16.dp)
                .rotate(chevronRot),
            )
          }
        }
      }
    }

    val menuMinWidth = with(density) { triggerWidthPx.toDp() }.coerceAtLeast(210.dp)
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
            .background(
              if (checked) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              } else {
                Color.Transparent
              },
            ),
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = optionLabel(opt),
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                color = if (checked) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
                fontSize = 14.sp,
              )
              if (!detail.isNullOrBlank()) {
                Text(
                  text = detail,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (checked) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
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
