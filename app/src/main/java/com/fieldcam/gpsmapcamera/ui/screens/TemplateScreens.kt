package com.fieldcam.gpsmapcamera.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import com.fieldcam.gpsmapcamera.model.DistanceUnit
import com.fieldcam.gpsmapcamera.model.MapPosition
import com.fieldcam.gpsmapcamera.model.MapStyle
import com.fieldcam.gpsmapcamera.model.PressureUnit
import com.fieldcam.gpsmapcamera.model.StampFont
import com.fieldcam.gpsmapcamera.model.StampOrientation
import com.fieldcam.gpsmapcamera.model.StampPosition
import com.fieldcam.gpsmapcamera.model.StampSize
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.model.TempUnit
import com.fieldcam.gpsmapcamera.model.WindUnit
import com.fieldcam.gpsmapcamera.ui.MainViewModel
import com.fieldcam.gpsmapcamera.ui.components.LiveStampOverlay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateSelectionScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
  onCustomize: () -> Unit,
) {
  val settings by viewModel.settings.collectAsState()
  val liveLoc by viewModel.liveLocation.collectAsState()
  val resolvedLoc by viewModel.resolvedLocation.collectAsState()
  val weather by viewModel.weather.collectAsState()
  val sensors by viewModel.sensors.collectAsState()
  val mapBmp by viewModel.miniMapBitmap.collectAsState()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Stamp Templates") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = onCustomize) {
            Icon(Icons.Default.Tune, contentDescription = "Customize")
          }
        },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(StampTemplateType.entries) { tpl ->
        val selected = settings.stampConfig.template == tpl
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.updateStampConfig { it.copy(template = tpl) } },
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(tpl.displayName, fontWeight = FontWeight.Bold)
                Text(tpl.description, style = MaterialTheme.typography.bodySmall)
              }
              if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
              }
            }
            Spacer(Modifier.height(8.dp))
            LiveStampOverlay(
              config = settings.stampConfig.copy(template = tpl),
              resolvedLoc = resolvedLoc,
              live = liveLoc,
              weather = weather,
              sensors = sensors,
              mapBitmap = mapBmp,
              isFrontCamera = false,
            )
            if (selected) {
              Spacer(Modifier.height(6.dp))
              Button(onClick = onCustomize, modifier = Modifier.align(Alignment.End)) {
                Text("Customize This Template")
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TemplateCustomizationScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val settings by viewModel.settings.collectAsState()
  val cfg = settings.stampConfig
  val liveLoc by viewModel.liveLocation.collectAsState()
  val resolvedLoc by viewModel.resolvedLocation.collectAsState()
  val weather by viewModel.weather.collectAsState()
  val sensors by viewModel.sensors.collectAsState()
  val mapBmp by viewModel.miniMapBitmap.collectAsState()

  val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
    if (uri != null) {
      viewModel.updateStampConfig { it.copy(logoPath = uri.toString(), showLogo = true) }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Customize: ${cfg.template.displayName}") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF0F172A)).padding(vertical = 6.dp)) {
        LiveStampOverlay(
          config = cfg,
          resolvedLoc = resolvedLoc,
          live = liveLoc,
          weather = weather,
          sensors = sensors,
          mapBitmap = mapBmp,
          isFrontCamera = false,
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item { Spacer(Modifier.height(6.dp)) }

        item { SectionHeader("Layout & Appearance") }

        item {
          Text("Stamp Position", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StampPosition.entries.forEach { pos ->
              FilterChip(
                selected = cfg.position == pos,
                onClick = { viewModel.updateStampConfig { it.copy(position = pos) } },
                label = { Text(pos.label) },
              )
            }
          }
        }

        item {
          var scaleText by remember { mutableStateOf(cfg.stampScalePercent.toString()) }
          LaunchedEffect(cfg.stampScalePercent) {
            if (scaleText.toIntOrNull() != cfg.stampScalePercent) {
              scaleText = cfg.stampScalePercent.toString()
            }
          }
          Text("Stamp Size (${cfg.stampScalePercent}%)", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StampSize.entries.forEach { sz ->
              val presetPct = (sz.scaleFactor * 100).toInt()
              FilterChip(
                selected = cfg.stampScalePercent == presetPct,
                onClick = {
                  scaleText = presetPct.toString()
                  viewModel.updateStampConfig { it.copy(size = sz, stampScalePercent = presetPct) }
                },
                label = { Text("${sz.label} ($presetPct%)") },
              )
            }
          }
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Slider(
              value = cfg.stampScalePercent.coerceIn(50, 180).toFloat(),
              onValueChange = { v ->
                val pct = v.toInt().coerceIn(50, 180)
                scaleText = pct.toString()
                viewModel.updateStampConfig { it.copy(stampScalePercent = pct) }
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
                  viewModel.updateStampConfig { it.copy(stampScalePercent = parsed) }
                }
              },
              label = { Text("%") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.width(82.dp),
            )
          }
        }

        item {
          Text("Stamp Orientation", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StampOrientation.entries.forEach { ori ->
              FilterChip(
                selected = cfg.orientation == ori,
                onClick = { viewModel.updateStampConfig { it.copy(orientation = ori) } },
                label = { Text(ori.label) },
              )
            }
          }
        }

        item {
          Text("Font Style", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StampFont.entries.forEach { f ->
              FilterChip(
                selected = cfg.font == f,
                onClick = { viewModel.updateStampConfig { it.copy(font = f) } },
                label = { Text(f.label) },
              )
            }
          }
        }

        item {
          Text("Background Color & Opacity", fontWeight = FontWeight.Medium)
          val bgColors = listOf(0xCC111827L, 0xCC000000L, 0x990F172AL, 0xCC0C4A6EL, 0xCC064E3BL, 0xCCFFFFFFL)
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            bgColors.forEach { c ->
              val isSelected = (cfg.bgColorArgb and 0x00FFFFFFL) == (c and 0x00FFFFFFL)
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(Color(c.toInt()))
                  .border(
                    width = if (isSelected) 3.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                    shape = CircleShape,
                  )
                  .clickable {
                    val alphaBits = cfg.bgColorArgb and 0xFF000000L
                    val merged = alphaBits or (c and 0x00FFFFFFL)
                    val autoText = if ((c and 0x00FFFFFFL) == 0x00FFFFFFL) 0xFF0F172AL else 0xFFFFFFFFL
                    viewModel.updateStampConfig { it.copy(bgColorArgb = merged, textColorArgb = autoText) }
                  },
              )
            }
          }

          Spacer(Modifier.height(8.dp))
          Text("Black Background Size, Height & Spacing", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = cfg.stampWidthPercent == 100 && cfg.stampPaddingPercent == 100 && cfg.stampLineSpacingPercent == 100 && cfg.stampMarginPercent == 100,
              onClick = {
                viewModel.updateStampConfig {
                  it.copy(
                    stampWidthPercent = 100,
                    stampPaddingPercent = 100,
                    stampLineSpacingPercent = 100,
                    stampCornerPercent = 100,
                    stampMarginPercent = 100,
                  )
                }
              },
              label = { Text("Default") },
            )
            FilterChip(
              selected = cfg.stampPaddingPercent <= 55 && cfg.stampLineSpacingPercent <= 75,
              onClick = {
                viewModel.updateStampConfig {
                  it.copy(
                    stampWidthPercent = 100,
                    stampPaddingPercent = 50,
                    stampLineSpacingPercent = 70,
                    stampCornerPercent = 75,
                    stampMarginPercent = 40,
                  )
                }
              },
              label = { Text("Compact Slim") },
            )
            FilterChip(
              selected = cfg.stampWidthPercent <= 80,
              onClick = {
                viewModel.updateStampConfig {
                  it.copy(
                    stampWidthPercent = 78,
                    stampPaddingPercent = 75,
                    stampLineSpacingPercent = 85,
                    stampCornerPercent = 110,
                    stampMarginPercent = 70,
                  )
                }
              },
              label = { Text("Narrow Badge") },
            )
          }

          Text("Background Opacity (${cfg.bgAlphaPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.bgAlphaPercent.toFloat(),
            onValueChange = { v ->
              val alphaByte = ((v.toInt().coerceIn(0, 100) * 255) / 100).toLong()
              val nextBg = (alphaByte shl 24) or (cfg.bgColorArgb and 0x00FFFFFFL)
              viewModel.updateStampConfig { it.copy(bgColorArgb = nextBg) }
            },
            valueRange = 0f..100f,
          )

          Text("Background Width (${cfg.stampWidthPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.stampWidthPercent.coerceIn(50, 100).toFloat(),
            onValueChange = { v ->
              viewModel.updateStampConfig { it.copy(stampWidthPercent = v.toInt().coerceIn(50, 100)) }
            },
            valueRange = 50f..100f,
          )

          Text("Background Height / Padding (${cfg.stampPaddingPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.stampPaddingPercent.coerceIn(30, 200).toFloat(),
            onValueChange = { v ->
              viewModel.updateStampConfig { it.copy(stampPaddingPercent = v.toInt().coerceIn(30, 200)) }
            },
            valueRange = 30f..200f,
          )

          Text("Line Spacing (${cfg.stampLineSpacingPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.stampLineSpacingPercent.coerceIn(50, 160).toFloat(),
            onValueChange = { v ->
              viewModel.updateStampConfig { it.copy(stampLineSpacingPercent = v.toInt().coerceIn(50, 160)) }
            },
            valueRange = 50f..160f,
          )

          Text("Corner Radius (${cfg.stampCornerPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.stampCornerPercent.coerceIn(0, 200).toFloat(),
            onValueChange = { v ->
              viewModel.updateStampConfig { it.copy(stampCornerPercent = v.toInt().coerceIn(0, 200)) }
            },
            valueRange = 0f..200f,
          )

          Text("Edge Margin (${cfg.stampMarginPercent}%)", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = cfg.stampMarginPercent.coerceIn(0, 150).toFloat(),
            onValueChange = { v ->
              viewModel.updateStampConfig { it.copy(stampMarginPercent = v.toInt().coerceIn(0, 150)) }
            },
            valueRange = 0f..150f,
          )
        }

        item {
          Text("Map Style & Position", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MapStyle.entries.forEach { ms ->
              FilterChip(
                selected = cfg.mapStyle == ms,
                onClick = { viewModel.updateStampConfig { it.copy(mapStyle = ms) } },
                label = { Text(ms.label) },
              )
            }
          }
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MapPosition.entries.forEach { mp ->
              FilterChip(
                selected = cfg.mapPosition == mp,
                onClick = { viewModel.updateStampConfig { it.copy(mapPosition = mp) } },
                label = { Text("Map ${mp.label}") },
              )
            }
          }
        }

        item { SectionHeader("Coordinate & Unit Formats") }

        item {
          Text("Coordinate Format (8 Types)", fontWeight = FontWeight.Medium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CoordinateFormat.entries.forEach { fmt ->
              FilterChip(
                selected = cfg.coordinateFormat == fmt,
                onClick = { viewModel.updateStampConfig { it.copy(coordinateFormat = fmt) } },
                label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }

        item {
          Text("Date Format Presets", fontWeight = FontWeight.Medium)
          val datePresets = listOf(
            "dd/MM/yyyy hh:mm a",
            "yyyy-MM-dd HH:mm:ss",
            "EEE, dd MMM yyyy hh:mm a",
            "MM/dd/yyyy hh:mm a",
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            datePresets.forEach { pat ->
              FilterChip(
                selected = cfg.dateFormatPattern == pat,
                onClick = { viewModel.updateStampConfig { it.copy(dateFormatPattern = pat) } },
                label = { Text(pat, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }

        item {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TempUnit.entries.forEach { u ->
              FilterChip(
                selected = cfg.tempUnit == u,
                onClick = { viewModel.updateStampConfig { it.copy(tempUnit = u) } },
                label = { Text(u.symbol) },
              )
            }
            DistanceUnit.entries.forEach { u ->
              FilterChip(
                selected = cfg.distanceUnit == u,
                onClick = { viewModel.updateStampConfig { it.copy(distanceUnit = u) } },
                label = { Text(u.label) },
              )
            }
          }
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WindUnit.entries.forEach { u ->
              FilterChip(
                selected = cfg.windUnit == u,
                onClick = { viewModel.updateStampConfig { it.copy(windUnit = u) } },
                label = { Text(u.label) },
              )
            }
            PressureUnit.entries.forEach { u ->
              FilterChip(
                selected = cfg.pressureUnit == u,
                onClick = { viewModel.updateStampConfig { it.copy(pressureUnit = u) } },
                label = { Text(u.label) },
              )
            }
          }
        }

        item { SectionHeader("Stamp Fields") }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ToggleRow("Map Thumbnail", cfg.showMap) { v -> viewModel.updateStampConfig { it.copy(showMap = v) } }
            ToggleRow("Short Address (City, State, Country)", cfg.showShortAddress) { v -> viewModel.updateStampConfig { it.copy(showShortAddress = v) } }
            ToggleRow("Full Address", cfg.showFullAddress) { v -> viewModel.updateStampConfig { it.copy(showFullAddress = v) } }
            ToggleRow("Country Flag", cfg.showCountryFlag) { v -> viewModel.updateStampConfig { it.copy(showCountryFlag = v) } }
            ToggleRow("Latitude / Longitude", cfg.showLatLng) { v -> viewModel.updateStampConfig { it.copy(showLatLng = v) } }
            ToggleRow("Plus Code", cfg.showPlusCode) { v -> viewModel.updateStampConfig { it.copy(showPlusCode = v) } }
            ToggleRow("Date & Time", cfg.showDateTime) { v -> viewModel.updateStampConfig { it.copy(showDateTime = v) } }
            ToggleRow("24-Hour Time", cfg.use24Hour) { v -> viewModel.updateStampConfig { it.copy(use24Hour = v) } }
            ToggleRow("Time Zone", cfg.showTimezone) { v -> viewModel.updateStampConfig { it.copy(showTimezone = v) } }
            ToggleRow("Temperature / Weather", cfg.showWeather) { v -> viewModel.updateStampConfig { it.copy(showWeather = v) } }
            ToggleRow("Humidity", cfg.showHumidity) { v -> viewModel.updateStampConfig { it.copy(showHumidity = v) } }
            ToggleRow("Wind Speed", cfg.showWind) { v -> viewModel.updateStampConfig { it.copy(showWind = v) } }
            ToggleRow("Atmospheric Pressure", cfg.showPressure) { v -> viewModel.updateStampConfig { it.copy(showPressure = v) } }
            ToggleRow("Air Quality Index (AQI)", cfg.showAqi) { v -> viewModel.updateStampConfig { it.copy(showAqi = v) } }
            ToggleRow("Altitude", cfg.showAltitude) { v -> viewModel.updateStampConfig { it.copy(showAltitude = v) } }
            ToggleRow("GPS Accuracy", cfg.showAccuracy) { v -> viewModel.updateStampConfig { it.copy(showAccuracy = v) } }
            ToggleRow("Compass", cfg.showCompass) { v -> viewModel.updateStampConfig { it.copy(showCompass = v) } }
            ToggleRow("Azimuth / Bearing", cfg.showAzimuth) { v -> viewModel.updateStampConfig { it.copy(showAzimuth = v) } }
            ToggleRow("Magnetic Field (µT)", cfg.showMagneticField) { v -> viewModel.updateStampConfig { it.copy(showMagneticField = v) } }
            ToggleRow("Sound Level (dB)", cfg.showSoundLevel) { v -> viewModel.updateStampConfig { it.copy(showSoundLevel = v) } }
            ToggleRow("Note / Hashtag", cfg.showNote) { v -> viewModel.updateStampConfig { it.copy(showNote = v) } }
            ToggleRow("Person Name", cfg.showPersonName) { v -> viewModel.updateStampConfig { it.copy(showPersonName = v) } }
            ToggleRow("Contact Number", cfg.showContactNumber) { v -> viewModel.updateStampConfig { it.copy(showContactNumber = v) } }
            ToggleRow("Sequence Numbering", cfg.showSequenceNumber) { v -> viewModel.updateStampConfig { it.copy(showSequenceNumber = v) } }
            ToggleRow("Front/Rear Camera Indicator", cfg.showCameraIndicator) { v -> viewModel.updateStampConfig { it.copy(showCameraIndicator = v) } }
            ToggleRow("Reporting Tag", cfg.showReportingTag) { v -> viewModel.updateStampConfig { it.copy(showReportingTag = v) } }
            ToggleRow("Brand Logo", cfg.showLogo) { v -> viewModel.updateStampConfig { it.copy(showLogo = v) } }
            ToggleRow("App Watermark", cfg.showWatermark) { v -> viewModel.updateStampConfig { it.copy(showWatermark = v) } }
          }
        }

        item { SectionHeader("Custom Stamp Text & Logo Studio") }

        item {
          var note by remember(cfg.noteText) { mutableStateOf(cfg.noteText) }
          var person by remember(cfg.personName) { mutableStateOf(cfg.personName) }
          var contact by remember(cfg.contactNumber) { mutableStateOf(cfg.contactNumber) }
          var tag by remember(cfg.reportingTag) { mutableStateOf(cfg.reportingTag) }
          var textLogo by remember(cfg.textLogoTitle) { mutableStateOf(cfg.textLogoTitle) }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = note,
              onValueChange = {
                note = it
                viewModel.updateStampConfig { s -> s.copy(noteText = it) }
              },
              label = { Text("Note / Hashtag") },
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = person,
              onValueChange = {
                person = it
                viewModel.updateStampConfig { s -> s.copy(personName = it) }
              },
              label = { Text("Person Name") },
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = contact,
              onValueChange = {
                contact = it
                viewModel.updateStampConfig { s -> s.copy(contactNumber = it) }
              },
              label = { Text("Contact Number") },
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = tag,
              onValueChange = {
                tag = it
                viewModel.updateStampConfig { s -> s.copy(reportingTag = it) }
              },
              label = { Text("Reporting Tag Label") },
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = textLogo,
              onValueChange = {
                textLogo = it
                viewModel.updateStampConfig { s -> s.copy(textLogoTitle = it, showLogo = it.isNotBlank() || s.logoPath.isNotBlank()) }
              },
              label = { Text("Generate Text Logo (e.g. ACME)") },
              modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                Text("Pick Logo Image")
              }
              if (cfg.logoPath.isNotBlank()) {
                OutlinedButton(onClick = { viewModel.updateStampConfig { it.copy(logoPath = "") } }) {
                  Text("Clear Image Logo")
                }
              }
            }
          }
        }

        item { Spacer(Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
fun SectionHeader(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 8.dp),
  )
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
