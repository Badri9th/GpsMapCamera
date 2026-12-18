package com.fieldcam.gpsmapcamera.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    topBar = {
      TopAppBar(
        title = { Text("Settings & File Manager") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Group 1: Camera & Media Quality / Resolution / Video FPS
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
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = !inspectFrontLens,
              onClick = { inspectFrontLens = false },
              label = { Text("Back Camera") },
            )
            FilterChip(
              selected = inspectFrontLens,
              onClick = { inspectFrontLens = true },
              label = { Text("Front Camera") },
            )
          }

          val specs = cameraSpecs
          if (specs == null) {
            Text(
              "Inspecting device camera hardware specs…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Text(
              "${specs.lensLabel}: Max Photo ${specs.maxPhotoSummary} • Video ${specs.maxVideoSummary} (${specs.maxFpsSummary})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )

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

            SettingDropdownField(
              label = "Photo Aspect Ratio",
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
              selectedText = selectedResOption.label,
              options = filteredResolutions,
              optionLabel = { it.label },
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
                label = "Frame Rate (FPS)",
                selectedText = if (effectiveFps == 0) "Auto FPS" else "$effectiveFps FPS",
                options = supportedFps,
                optionLabel = { fps -> if (fps == 0) "Auto FPS" else "$fps FPS" },
                isSelected = { it == effectiveFps },
                onSelect = { fps ->
                  viewModel.updateSettings { it.copy(videoFps = fps) }
                },
                modifier = Modifier.weight(1f),
              )
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
          Text(
            "Photo JPEG Quality (${settings.effectiveJpegQuality}%)",
            fontWeight = FontWeight.Medium,
          )
          Text(
            "95% gives visually identical photos at ~2× smaller size; 100% disables quantization loss.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PhotoQuality.entries.forEach { pq ->
              val selected = settings.effectiveJpegQuality == pq.jpegQuality
              FilterChip(
                selected = selected,
                onClick = {
                  viewModel.updateSettings {
                    it.copy(photoQuality = pq, customJpegQuality = pq.jpegQuality)
                  }
                },
                label = { Text(pq.label, fontSize = 12.sp) },
              )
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
          subtitle = "Tap: ${settings.touchAction.label} • Vol: ${settings.volumeButtonAction.label} • $enabledCount/5 options on",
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
              label = "Volume Button",
              selectedText = settings.volumeButtonAction.label,
              options = VolumeButtonAction.entries,
              optionLabel = { it.label },
              isSelected = { it == settings.volumeButtonAction },
              onSelect = { va -> viewModel.updateSettings { it.copy(volumeButtonAction = va) } },
              modifier = Modifier.weight(1f),
            )
          }
          HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
          ToggleRow("Save Original Unstamped Photo", settings.saveOriginalPhoto) { v ->
            viewModel.updateSettings { it.copy(saveOriginalPhoto = v) }
          }
          ToggleRow("Mirror Front Camera", settings.mirrorFrontCamera) { v ->
            viewModel.updateSettings { it.copy(mirrorFrontCamera = v) }
          }
          ToggleRow("Show Camera Horizon Level", settings.showCameraLevel) { v ->
            viewModel.updateSettings { it.copy(showCameraLevel = v) }
          }
          ToggleRow("Ask for Note After Every Photo", settings.askNoteAfterCapture) { v ->
            viewModel.updateSettings { it.copy(askNoteAfterCapture = v) }
          }
          ToggleRow("Quick Share After Capture", settings.quickShareAfterCapture) { v ->
            viewModel.updateSettings { it.copy(quickShareAfterCapture = v) }
          }
        }
      }

      // Group 3: Project Profiles & Folders
      item {
        val activeProf = settings.projectProfiles.firstOrNull { it.id == settings.activeProfileId }?.name ?: "None"
        SettingsGroupCard(
          title = "Project Profiles & Folders",
          subtitle = "Folder: ${settings.activeFolderName} • Active Profile: $activeProf",
          icon = Icons.Default.Folder,
          expanded = expandProjectsFolders,
          onToggle = { expandProjectsFolders = !expandProjectsFolders },
        ) {
          Text("One-Tap Project / Site Profiles", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          settings.projectProfiles.forEach { prof ->
            val isActive = settings.activeProfileId == prof.id
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.applyProjectProfile(prof) },
            ) {
              Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(prof.name, fontWeight = FontWeight.Bold)
                  Text(
                    "Folder: ${prof.folderName} • Tag: ${prof.reportingTag} • ${prof.template.displayName.replace(" Template", "")}",
                    style = MaterialTheme.typography.bodySmall,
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
            OutlinedButton(onClick = {
              if (newProfileName.isNotBlank()) {
                viewModel.saveCurrentAsProfile(newProfileName)
                newProfileName = ""
              }
            }) {
              Text("Save")
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          Text("Save Folder (Pictures/GPS Map Camera)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          SettingDropdownField(
            label = "Active Folder",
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
          Text(
            "Filename Preview: $preview.jpg",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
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
              Text(token.type.label, modifier = Modifier.weight(1f).padding(start = 8.dp))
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
            Card(
              modifier = Modifier.fillMaxWidth().clickable {
                viewModel.updateStampConfig { it.copy(noteText = n.content, showNote = true) }
                viewModel.setBanner("Applied note: ${n.title}")
              },
            ) {
              Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(n.title, fontWeight = FontWeight.Bold)
                  Text(n.content, style = MaterialTheme.typography.bodySmall)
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
          OutlinedButton(onClick = {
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
            selectedText = settings.themeMode.label,
            options = ThemeMode.entries,
            optionLabel = { it.label },
            isSelected = { it == settings.themeMode },
            onSelect = { tm -> viewModel.updateSettings { it.copy(themeMode = tm) } },
          )
          HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
          Text("Quick User Guide", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          Text("• Templates: Tap the stamp card or Templates icon to switch between 6 templates and customize 24+ fields.", style = MaterialTheme.typography.bodySmall)
          Text("• Geofenced Locations: Add saved locations with a radius (e.g. 100m). You can restrict them to In Range or allow anytime.", style = MaterialTheme.typography.bodySmall)
          Text("• Reports: Export branded PDF Photo Reports, side-by-side Before/After PDFs, or Word/Excel/CSV files.", style = MaterialTheme.typography.bodySmall)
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
          Text(
            "Current Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            "Checks GitHub releases (version.json) for signed in-app APK upgrades without uninstalling.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ToggleRow("Auto-Check Updates When Camera Opens", settings.autoCheckUpdates) { v ->
            viewModel.updateSettings { it.copy(autoCheckUpdates = v) }
          }

          Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(updateState.statusText, fontWeight = FontWeight.Medium)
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
private fun SettingsGroupCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  expanded: Boolean,
  onToggle: () -> Unit,
  content: @Composable () -> Unit,
) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggle)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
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
        Icon(
          imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
          contentDescription = if (expanded) "Collapse" else "Expand",
        )
      }
      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider()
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
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier = modifier) {
    OutlinedTextField(
      value = selectedText,
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      label = { Text(label) },
      trailingIcon = {
        Icon(
          imageVector = Icons.Default.ArrowDropDown,
          contentDescription = "Select $label",
        )
      },
      modifier = Modifier.fillMaxWidth(),
    )
    Box(
      modifier = Modifier
        .matchParentSize()
        .clickable { expanded = true },
    )
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      options.forEach { opt ->
        val checked = isSelected(opt)
        DropdownMenuItem(
          text = {
            Text(
              text = optionLabel(opt),
              fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            )
          },
          trailingIcon = if (checked) {
            {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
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
