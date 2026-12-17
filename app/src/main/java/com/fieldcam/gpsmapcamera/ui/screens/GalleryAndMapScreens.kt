package com.fieldcam.gpsmapcamera.ui.screens

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.rememberAsyncImagePainter
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.data.MediaRepository
import com.fieldcam.gpsmapcamera.model.CoordinateFormat
import com.fieldcam.gpsmapcamera.model.MediaItem
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.StampPosition
import com.fieldcam.gpsmapcamera.model.StampTemplateType
import com.fieldcam.gpsmapcamera.stamp.StampBitmapRenderer
import com.fieldcam.gpsmapcamera.ui.MainViewModel
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class GroupMode(val label: String) {
  DATE("By Date"),
  MONTH("By Month"),
  YEAR("By Year"),
  NONE("No Grouping"),
}

private enum class SortMode(val label: String) {
  NEWEST("Newest"),
  OLDEST("Oldest"),
  LARGEST("Largest"),
  SMALLEST("Smallest"),
  NAME_AZ("Name A–Z"),
}

private enum class GpsFilter(val label: String) {
  ALL("All"),
  WITH_GPS("GPS Tagged"),
  NO_GPS("No GPS"),
}

private enum class OrientationFilter(val label: String) {
  ALL("All"),
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
  onOpenViewer: (MediaItem) -> Unit,
  onOpenPhotoMap: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val items by viewModel.mediaItems.collectAsState()
  var filterType by remember { mutableStateOf("ALL") } // ALL, PHOTOS, VIDEOS
  var selectedFolder by remember { mutableStateOf("ALL") }
  var selectedYear by remember { mutableStateOf("ALL") }
  var sortMode by remember { mutableStateOf(SortMode.NEWEST) }
  var groupMode by remember { mutableStateOf(GroupMode.DATE) }
  var gpsFilter by remember { mutableStateOf(GpsFilter.ALL) }
  var orientationFilter by remember { mutableStateOf(OrientationFilter.ALL) }
  var showSortFilterDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var pendingConsentItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
  var searchQuery by remember { mutableStateOf("") }
  var fromDateMs by remember { mutableStateOf<Long?>(null) }
  var toDateMs by remember { mutableStateOf<Long?>(null) }
  var showSearchPanel by remember { mutableStateOf(false) }

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Gallery, 1 = Add GPS Stamp
  var selectionMode by remember { mutableStateOf(false) }
  val selectedKeys = remember { mutableStateListOf<String>() }

  val deleteConsentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartIntentSenderForResult(),
  ) { result ->
    val approved = result.resultCode == Activity.RESULT_OK
    viewModel.finishConsentDelete(pendingConsentItems, approved)
    pendingConsentItems = emptyList()
    if (approved) {
      selectedKeys.clear()
      selectionMode = false
    }
  }

  fun itemKey(item: MediaItem) = "${item.isVideo}_${item.id}"

  LaunchedEffect(Unit) {
    viewModel.refreshMedia()
  }

  val yearFmt = remember { SimpleDateFormat("yyyy", Locale.getDefault()) }
  val monthFmt = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

  val folders = remember(items) { listOf("ALL") + items.map { it.folderName }.distinct() }
  val years = remember(items) {
    listOf("ALL") + items.map { yearFmt.format(Date(it.dateAddedSec * 1000L)) }.distinct().sortedDescending()
  }

  val hasActiveFilters = filterType != "ALL" ||
    selectedFolder != "ALL" ||
    selectedYear != "ALL" ||
    sortMode != SortMode.NEWEST ||
    groupMode != GroupMode.DATE ||
    gpsFilter != GpsFilter.ALL ||
    orientationFilter != OrientationFilter.ALL

  val filtered = remember(
    items,
    filterType,
    selectedFolder,
    selectedYear,
    sortMode,
    gpsFilter,
    orientationFilter,
    searchQuery,
    fromDateMs,
    toDateMs,
  ) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val base = items.filter { item ->
      val typeOk = when (filterType) {
        "PHOTOS" -> !item.isVideo
        "VIDEOS" -> item.isVideo
        else -> true
      }
      val folderOk = selectedFolder == "ALL" || item.folderName == selectedFolder
      val itemMs = item.dateAddedSec * 1000L
      val itemYear = yearFmt.format(Date(itemMs))
      val yearOk = selectedYear == "ALL" || itemYear == selectedYear
      val gpsOk = when (gpsFilter) {
        GpsFilter.ALL -> true
        GpsFilter.WITH_GPS -> item.latitude != null && item.longitude != null
        GpsFilter.NO_GPS -> item.latitude == null || item.longitude == null
      }
      val orientOk = when (orientationFilter) {
        OrientationFilter.ALL -> true
        OrientationFilter.PORTRAIT -> item.height >= item.width
        OrientationFilter.LANDSCAPE -> item.width > item.height
      }
      val searchOk = q.isBlank() ||
        item.displayName.lowercase(Locale.getDefault()).contains(q) ||
        item.folderName.lowercase(Locale.getDefault()).contains(q) ||
        item.addressHint.lowercase(Locale.getDefault()).contains(q) ||
        (item.latitude != null && String.format(Locale.US, "%.4f,%.4f", item.latitude, item.longitude).contains(q))
      val fromOk = fromDateMs == null || itemMs >= fromDateMs!!
      val toOk = toDateMs == null || itemMs <= toDateMs!!
      typeOk && folderOk && yearOk && gpsOk && orientOk && searchOk && fromOk && toOk
    }
    when (sortMode) {
      SortMode.NEWEST -> base.sortedByDescending { it.dateAddedSec }
      SortMode.OLDEST -> base.sortedBy { it.dateAddedSec }
      SortMode.LARGEST -> base.sortedByDescending { it.sizeBytes }
      SortMode.SMALLEST -> base.sortedBy { it.sizeBytes }
      SortMode.NAME_AZ -> base.sortedBy { it.displayName.lowercase(Locale.getDefault()) }
    }
  }

  val grouped = remember(filtered, groupMode) {
    when (groupMode) {
      GroupMode.NONE -> listOf("" to filtered)
      GroupMode.DATE -> filtered.groupBy { dateFmt.format(Date(it.dateAddedSec * 1000L)) }.toList()
      GroupMode.MONTH -> filtered.groupBy { monthFmt.format(Date(it.dateAddedSec * 1000L)) }.toList()
      GroupMode.YEAR -> filtered.groupBy { yearFmt.format(Date(it.dateAddedSec * 1000L)) }.toList()
    }
  }

  fun shareSelectedFiles() {
    val chosen = filtered.filter { itemKey(it) in selectedKeys }
    if (chosen.isEmpty()) return
    val uris = ArrayList(chosen.map { Uri.parse(it.uriString) })
    val hasImages = chosen.any { !it.isVideo }
    val hasVideos = chosen.any { it.isVideo }
    val mime = when {
      hasImages && hasVideos -> "*/*"
      hasVideos -> "video/*"
      else -> "image/*"
    }
    val intent = if (uris.size == 1) {
      Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uris.first())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    } else {
      Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = mime
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }
    context.startActivity(Intent.createChooser(intent, "Share ${uris.size} file(s)"))
  }

  Scaffold(
    topBar = {
      if (selectionMode) {
        TopAppBar(
          title = { Text("${selectedKeys.size} Selected") },
          navigationIcon = {
            IconButton(onClick = {
              selectionMode = false
              selectedKeys.clear()
            }) {
              Icon(Icons.Default.Close, contentDescription = "Cancel Selection")
            }
          },
          actions = {
            IconButton(onClick = {
              if (selectedKeys.size == filtered.size) {
                selectedKeys.clear()
              } else {
                selectedKeys.clear()
                selectedKeys.addAll(filtered.map { itemKey(it) })
              }
            }) {
              Icon(Icons.Default.SelectAll, contentDescription = "Select All")
            }
            IconButton(
              enabled = selectedKeys.isNotEmpty(),
              onClick = { shareSelectedFiles() },
            ) {
              Icon(Icons.Default.Share, contentDescription = "Share Selected")
            }
            IconButton(
              enabled = selectedKeys.isNotEmpty(),
              onClick = { showDeleteConfirm = true },
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Delete Selected")
            }
          },
        )
      } else {
        TopAppBar(
          title = { Text(if (selectedTab == 0) "Preview (${filtered.size})" else "Stamp Gallery Photo") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          actions = {
            if (selectedTab == 0) {
              IconButton(onClick = { showSearchPanel = !showSearchPanel }) {
                Icon(Icons.Default.Search, contentDescription = "Search & Date Range")
              }
              IconButton(onClick = { showSortFilterDialog = true }) {
                BadgedBox(
                  badge = {
                    if (hasActiveFilters) {
                      Badge()
                    }
                  },
                ) {
                  Icon(Icons.Default.Tune, contentDescription = "Sort & Filter")
                }
              }
              IconButton(onClick = { selectionMode = true }) {
                Icon(Icons.Default.CheckBox, contentDescription = "Select Multiple")
              }
              IconButton(onClick = onOpenPhotoMap) {
                Icon(Icons.Default.Map, contentDescription = "Image on Map")
              }
            }
          },
        )
      }
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      if (!selectionMode) {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Gallery (${filtered.size})") },
            icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Add GPS Stamp") },
            icon = { Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
        }
      }

      if (selectedTab == 1 && !selectionMode) {
        GalleryStampPhotoTab(
          viewModel = viewModel,
          onSavedSuccess = { selectedTab = 0 },
        )
      } else {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
          if (showSearchPanel || searchQuery.isNotBlank() || fromDateMs != null || toDateMs != null) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search name, folder, address, GPS…", fontSize = 13.sp) },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear Search", modifier = Modifier.size(18.dp))
                  }
                }
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = {
                  val cal = Calendar.getInstance().apply { timeInMillis = fromDateMs ?: System.currentTimeMillis() }
                  DatePickerDialog(
                    context,
                    { _, y, m, d ->
                      cal.set(y, m, d, 0, 0, 0)
                      cal.set(Calendar.MILLISECOND, 0)
                      fromDateMs = cal.timeInMillis
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                  ).show()
                },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  fromDateMs?.let { "From: ${dateFmt.format(Date(it))}" } ?: "From Date",
                  fontSize = 11.sp,
                )
              }
              OutlinedButton(
                onClick = {
                  val cal = Calendar.getInstance().apply { timeInMillis = toDateMs ?: System.currentTimeMillis() }
                  DatePickerDialog(
                    context,
                    { _, y, m, d ->
                      cal.set(y, m, d, 23, 59, 59)
                      cal.set(Calendar.MILLISECOND, 999)
                      toDateMs = cal.timeInMillis
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                  ).show()
                },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  toDateMs?.let { "To: ${dateFmt.format(Date(it))}" } ?: "To Date",
                  fontSize = 11.sp,
                )
              }
              if (fromDateMs != null || toDateMs != null) {
                IconButton(onClick = {
                  fromDateMs = null
                  toDateMs = null
                }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear Date Range", modifier = Modifier.size(18.dp))
                }
              }
            }
          }
          if (hasActiveFilters) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val summaryParts = buildList {
                if (sortMode != SortMode.NEWEST) add(sortMode.label)
                if (groupMode != GroupMode.DATE) add(groupMode.label)
                if (filterType != "ALL") add(if (filterType == "PHOTOS") "Photos" else "Videos")
                if (gpsFilter != GpsFilter.ALL) add(gpsFilter.label)
                if (orientationFilter != OrientationFilter.ALL) add(orientationFilter.label)
                if (selectedYear != "ALL") add(selectedYear)
                if (selectedFolder != "ALL") add(selectedFolder)
              }
              Text(
                text = "Active: ${summaryParts.joinToString(" • ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = {
                filterType = "ALL"
                selectedFolder = "ALL"
                selectedYear = "ALL"
                sortMode = SortMode.NEWEST
                groupMode = GroupMode.DATE
                gpsFilter = GpsFilter.ALL
                orientationFilter = OrientationFilter.ALL
              }) {
                Text("Reset", fontSize = 11.sp)
              }
            }
          }

      if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("No captured photos or videos found.")
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Fixed(3),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxSize().padding(top = 6.dp),
        ) {
          grouped.forEach { (header, groupItems) ->
            if (header.isNotBlank()) {
              item(span = { GridItemSpan(3) }, key = "hdr_$header") {
                val groupKeys = groupItems.map { itemKey(it) }
                val allDaySelected = groupKeys.isNotEmpty() && groupKeys.all { it in selectedKeys }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp, end = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "$header (${groupItems.size})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Box(
                    modifier = Modifier
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(if (allDaySelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                      .border(
                        width = 1.8.dp,
                        color = if (allDaySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                      )
                      .clickable {
                        if (!selectionMode) selectionMode = true
                        if (allDaySelected) {
                          selectedKeys.removeAll(groupKeys.toSet())
                          if (selectedKeys.isEmpty()) selectionMode = false
                        } else {
                          groupKeys.forEach { k -> if (k !in selectedKeys) selectedKeys.add(k) }
                        }
                      },
                    contentAlignment = Alignment.Center,
                  ) {
                    if (allDaySelected) {
                      Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected all for $header",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }

            items(groupItems, key = { itemKey(it) }) { item ->
              val key = itemKey(item)
              val isSelected = key in selectedKeys
              val thumb by produceState<Bitmap?>(initialValue = null, key1 = item.uriString, key2 = item.isVideo) {
                value = MediaRepository.loadThumbnailBitmap(context, item.uriString, item.isVideo, 320)
              }

              Box(
                modifier = Modifier
                  .aspectRatio(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color(0xFF1E293B))
                  .border(
                    width = if (isSelected) 3.dp else 0.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                  )
                  .combinedClickable(
                    onClick = {
                      if (selectionMode) {
                        if (isSelected) selectedKeys.remove(key) else selectedKeys.add(key)
                      } else {
                        onOpenViewer(item)
                      }
                    },
                    onLongClick = {
                      if (!selectionMode) selectionMode = true
                      if (!isSelected) selectedKeys.add(key)
                    },
                  ),
              ) {
                if (thumb != null) {
                  Image(
                    bitmap = thumb!!.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else if (!item.isVideo) {
                  Image(
                    painter = rememberAsyncImagePainter(Uri.parse(item.uriString)),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }

                if (item.isVideo) {
                  Icon(
                    Icons.Default.PlayCircleFilled,
                    contentDescription = "Video",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center).size(34.dp),
                  )
                }

                if (item.latitude != null) {
                  Text(
                    text = "GPS",
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier
                      .align(Alignment.BottomStart)
                      .background(Color.Black.copy(alpha = 0.65f))
                      .padding(horizontal = 4.dp, vertical = 1.dp),
                  )
                }

                if (selectionMode) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(4.dp)
                      .size(22.dp)
                      .clip(CircleShape)
                      .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f))
                      .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isSelected) {
                      Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
      }
    }

    if (showSortFilterDialog) {
      val totalBytes = remember(filtered) { filtered.sumOf { it.sizeBytes } }
      val totalMb = String.format(Locale.US, "%.1f MB", totalBytes / (1024.0 * 1024.0))
      AlertDialog(
        onDismissRequest = { showSortFilterDialog = false },
        title = { Text("Sort & Filter Media") },
        text = {
          Column(
            modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              "Showing ${filtered.size} of ${items.size} items ($totalMb)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )

            Text("Sort Order", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              SortMode.entries.forEach { sm ->
                FilterChip(
                  selected = sortMode == sm,
                  onClick = { sortMode = sm },
                  label = { Text(sm.label, fontSize = 11.sp) },
                )
              }
            }

            HorizontalDivider()
            Text("Group By", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              GroupMode.entries.forEach { gm ->
                FilterChip(
                  selected = groupMode == gm,
                  onClick = { groupMode = gm },
                  label = { Text(gm.label, fontSize = 11.sp) },
                )
              }
            }

            HorizontalDivider()
            Text("Media Type", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("ALL" to "All", "PHOTOS" to "Photos", "VIDEOS" to "Videos").forEach { (k, label) ->
                FilterChip(
                  selected = filterType == k,
                  onClick = { filterType = k },
                  label = { Text(label, fontSize = 11.sp) },
                )
              }
            }

            HorizontalDivider()
            Text("GPS Location Tag", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              GpsFilter.entries.forEach { gf ->
                FilterChip(
                  selected = gpsFilter == gf,
                  onClick = { gpsFilter = gf },
                  label = { Text(gf.label, fontSize = 11.sp) },
                )
              }
            }

            HorizontalDivider()
            Text("Orientation", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OrientationFilter.entries.forEach { of ->
                FilterChip(
                  selected = orientationFilter == of,
                  onClick = { orientationFilter = of },
                  label = { Text(of.label, fontSize = 11.sp) },
                )
              }
            }

            if (years.size > 2) {
              HorizontalDivider()
              Text("Year", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                years.forEach { yr ->
                  FilterChip(
                    selected = selectedYear == yr,
                    onClick = { selectedYear = yr },
                    label = { Text(if (yr == "ALL") "All Years" else yr, fontSize = 11.sp) },
                  )
                }
              }
            }

            if (folders.size > 2) {
              HorizontalDivider()
              Text("Folder", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                folders.forEach { folder ->
                  FilterChip(
                    selected = selectedFolder == folder,
                    onClick = { selectedFolder = folder },
                    label = { Text(if (folder == "ALL") "All Folders" else folder, fontSize = 11.sp) },
                  )
                }
              }
            }
          }
        },
        dismissButton = {
          TextButton(onClick = {
            filterType = "ALL"
            selectedFolder = "ALL"
            selectedYear = "ALL"
            sortMode = SortMode.NEWEST
            groupMode = GroupMode.DATE
            gpsFilter = GpsFilter.ALL
            orientationFilter = OrientationFilter.ALL
          }) {
            Text("Reset All")
          }
        },
        confirmButton = {
          Button(onClick = { showSortFilterDialog = false }) {
            Text("Done")
          }
        },
      )
    }

    if (showDeleteConfirm) {
      val toDelete = filtered.filter { itemKey(it) in selectedKeys }
      AlertDialog(
        onDismissRequest = { showDeleteConfirm = false },
        title = { Text("Delete ${toDelete.size} item(s)?") },
        text = { Text("Are you sure you want to permanently delete the selected photo(s)/video(s) from your device?") },
        dismissButton = {
          TextButton(onClick = { showDeleteConfirm = false }) {
            Text("Cancel")
          }
        },
        confirmButton = {
          Button(
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
            onClick = {
              showDeleteConfirm = false
              scope.launch {
                val res = viewModel.deleteMediaBatch(toDelete)
                if (res.systemConsentIntentSender != null) {
                  pendingConsentItems = res.pendingItems
                  deleteConsentLauncher.launch(
                    IntentSenderRequest.Builder(res.systemConsentIntentSender).build(),
                  )
                } else {
                  selectedKeys.clear()
                  selectionMode = false
                }
              }
            },
          ) {
            Text("Delete", color = Color.White)
          }
        },
      )
    }
  }
}
}

private enum class GalleryStampLocSource(val label: String) {
  CURRENT_GPS("Current GPS"),
  PHOTO_EXIF("Photo EXIF"),
  SAVED("Saved Spot"),
  CUSTOM("Custom"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GalleryStampPhotoTab(
  viewModel: MainViewModel,
  onSavedSuccess: () -> Unit,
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
  var photoMeta by remember { mutableStateOf<StampBitmapRenderer.PickedPhotoMetadata?>(null) }
  var exifResolvedLoc by remember { mutableStateOf<ResolvedStampLocation?>(null) }

  var locSource by remember { mutableStateOf(GalleryStampLocSource.CURRENT_GPS) }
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
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.PickMultipleVisualMedia(30)
  ) { uris ->
    if (uris.isNotEmpty()) {
      pickedUris.clear()
      pickedUris.addAll(uris)
      selectedPreviewIndex = 0
      statusMsg = null
    }
  }

  LaunchedEffect(currentPreviewUri) {
    val uri = currentPreviewUri ?: return@LaunchedEffect
    val meta = StampBitmapRenderer.readPhotoMetadata(context, uri)
    photoMeta = meta
    if (meta?.exifLatLng != null) {
      val (lat, lng) = meta.exifLatLng
      exifResolvedLoc = viewModel.resolveCoordinatesToLocation(lat, lng)
      if (pickedUris.size == 1) locSource = GalleryStampLocSource.PHOTO_EXIF
    } else {
      exifResolvedLoc = null
      if (locSource == GalleryStampLocSource.PHOTO_EXIF) {
        locSource = GalleryStampLocSource.CURRENT_GPS
      }
    }
    if (!useCustomDateTime && meta?.exifTimestampMs != null) {
      customTimestampMs = meta.exifTimestampMs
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
    exifResolvedLoc,
    savedLocations,
    selectedSavedId,
    customResolved,
    customLatText,
    customLngText,
    customShortText,
    customFullText,
  ) {
    when (locSource) {
      GalleryStampLocSource.CURRENT_GPS -> currentResolved
      GalleryStampLocSource.PHOTO_EXIF -> exifResolvedLoc ?: currentResolved
      GalleryStampLocSource.SAVED -> {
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
      GalleryStampLocSource.CUSTOM -> {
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
    value = StampBitmapRenderer.renderGalleryStampPreview(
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

  fun runBatchStamp(andShare: Boolean) {
    if (pickedUris.isEmpty() || isSaving) return
    val urisSnapshot = pickedUris.toList()
    isSaving = true
    statusMsg = null
    scope.launch {
      val savedUris = ArrayList<Uri>()
      for ((idx, uri) in urisSnapshot.withIndex()) {
        saveProgressText = "Stamping ${idx + 1} / ${urisSnapshot.size}…"
        val perPhotoLoc = if (locSource == GalleryStampLocSource.PHOTO_EXIF) {
          val m = StampBitmapRenderer.readPhotoMetadata(context, uri)
          if (m?.exifLatLng != null) {
            viewModel.resolveCoordinatesToLocation(m.exifLatLng.first, m.exifLatLng.second)
          } else {
            activeResolvedLoc
          }
        } else {
          activeResolvedLoc
        }
        val saved = viewModel.stampGalleryPhoto(uri, activeStampConfig, perPhotoLoc, activeTimestampMs)
        if (saved != null) savedUris += saved
      }
      isSaving = false
      saveProgressText = null
      if (savedUris.isNotEmpty()) {
        statusMsg = "Saved ${savedUris.size} GPS-stamped photo(s)!"
        if (andShare) {
          val shareIntent = if (savedUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
              type = "image/jpeg"
              putExtra(Intent.EXTRA_STREAM, savedUris.first())
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
              type = "image/jpeg"
              putParcelableArrayListExtra(Intent.EXTRA_STREAM, savedUris)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          }
          context.startActivity(Intent.createChooser(shareIntent, "Share ${savedUris.size} Stamped Photo(s)"))
        } else {
          onSavedSuccess()
        }
      } else {
        statusMsg = "Failed to stamp selected photos."
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Button(
      onClick = {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(
        if (pickedUris.isEmpty()) "Pick Photo(s) from Gallery"
        else "Change Selection (${pickedUris.size} selected)"
      )
    }

    if (pickedUris.isEmpty()) {
      Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Stamp Existing Gallery Photos", fontWeight = FontWeight.Bold)
          Text(
            "Select one or multiple photos from your gallery or downloads to insert your GPS map, address, coordinates, weather, custom date/time, and notes.",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    } else {
      if (pickedUris.size > 1) {
        Text(
          text = "Selected ${pickedUris.size} photos • Previewing #${selectedPreviewIndex + 1}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          itemsIndexed(pickedUris) { idx, uri ->
            val isActive = idx == selectedPreviewIndex
            val thumbBmp by produceState<Bitmap?>(initialValue = null, key1 = uri) {
              value = MediaRepository.loadThumbnailBitmap(context, uri.toString(), false, 160)
            }
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(
                  width = if (isActive) 2.5.dp else 1.dp,
                  color = if (isActive) MaterialTheme.colorScheme.primary else Color.Gray,
                  shape = RoundedCornerShape(8.dp),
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
              Box(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(2.dp)
                  .size(18.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.7f))
                  .clickable {
                    pickedUris.removeAt(idx)
                    if (selectedPreviewIndex >= pickedUris.size) {
                      selectedPreviewIndex = (pickedUris.size - 1).coerceAtLeast(0)
                    }
                  },
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
              }
            }
          }
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 180.dp, max = 320.dp)
          .clip(RoundedCornerShape(10.dp))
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
          CircularProgressIndicator()
        }
      }

      photoMeta?.let { meta ->
        val dtStr = meta.exifTimestampMs?.let {
          SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(it))
        } ?: "No EXIF timestamp"
        Text(
          text = "Photo: ${meta.width}×${meta.height} • $dtStr",
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Text("Location to Stamp", fontWeight = FontWeight.SemiBold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GalleryStampLocSource.entries.forEach { src ->
          val enabled = when (src) {
            GalleryStampLocSource.PHOTO_EXIF -> photoMeta?.exifLatLng != null
            GalleryStampLocSource.SAVED -> savedLocations.isNotEmpty()
            else -> true
          }
          FilterChip(
            selected = locSource == src,
            enabled = enabled,
            onClick = { locSource = src },
            label = { Text(src.label, fontSize = 11.sp) },
          )
        }
      }

      if (locSource == GalleryStampLocSource.SAVED && savedLocations.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          savedLocations.forEach { savedLoc ->
            FilterChip(
              selected = selectedSavedId == savedLoc.id,
              onClick = { selectedSavedId = savedLoc.id },
              label = { Text(savedLoc.title, fontSize = 11.sp) },
            )
          }
        }
      }

      if (locSource == GalleryStampLocSource.CUSTOM) {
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

      Text("Date & Time", fontWeight = FontWeight.SemiBold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
          selected = !useCustomDateTime,
          onClick = { useCustomDateTime = false },
          label = { Text("Current Time", fontSize = 11.sp) },
        )
        FilterChip(
          selected = useCustomDateTime,
          onClick = { useCustomDateTime = true },
          label = { Text("Custom Date & Time", fontSize = 11.sp) },
        )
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
          OutlinedButton(
            onClick = {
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
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(dateLabel, fontSize = 12.sp)
          }

          OutlinedButton(
            onClick = {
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
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(timeLabel, fontSize = 12.sp)
          }
        }
      }

      Text("Template & Position", fontWeight = FontWeight.SemiBold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StampTemplateType.entries.forEach { tpl ->
          FilterChip(
            selected = selectedTemplate == tpl,
            onClick = { selectedTemplate = tpl },
            label = { Text(tpl.displayName.replace(" Template", ""), fontSize = 11.sp) },
          )
        }
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StampPosition.entries.forEach { pos ->
          FilterChip(
            selected = selectedPosition == pos,
            onClick = { selectedPosition = pos },
            label = { Text("Stamp: ${pos.label}", fontSize = 11.sp) },
          )
        }
      }

      Text("Stamp Scale / Size ($stampScalePercent%)", fontWeight = FontWeight.SemiBold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(75, 100, 125, 150).forEach { pct ->
          FilterChip(
            selected = stampScalePercent == pct,
            onClick = {
              stampScalePercent = pct
              scaleText = pct.toString()
            },
            label = { Text("$pct%", fontSize = 11.sp) },
          )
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
          modifier = Modifier.width(78.dp),
        )
      }

      OutlinedTextField(
        value = noteText,
        onValueChange = { noteText = it },
        label = { Text("Note on Photo (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      statusMsg?.let { msg ->
        Text(msg, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
      }
      saveProgressText?.let { prog ->
        Text(prog, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val countLabel = if (pickedUris.size > 1) " (${pickedUris.size})" else ""
        Button(
          enabled = !isSaving && pickedUris.isNotEmpty(),
          onClick = { runBatchStamp(andShare = false) },
          modifier = Modifier.weight(1f),
        ) {
          if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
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
      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
  item: MediaItem,
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var showInfo by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var pendingConsentItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

  val deleteConsentLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartIntentSenderForResult(),
  ) { result ->
    val approved = result.resultCode == Activity.RESULT_OK
    viewModel.finishConsentDelete(pendingConsentItems, approved)
    pendingConsentItems = emptyList()
    if (approved) {
      onBack()
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(item.displayName, maxLines = 1) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showInfo = true }) {
            Icon(Icons.Default.Info, contentDescription = "Info")
          }
          IconButton(onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
              type = if (item.isVideo) "video/mp4" else "image/jpeg"
              putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Media"))
          }) {
            Icon(Icons.Default.Share, contentDescription = "Share")
          }
          IconButton(onClick = { showDeleteConfirm = true }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete")
          }
        },
      )
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black),
        contentAlignment = Alignment.Center,
      ) {
        if (!item.isVideo) {
          Image(
            painter = rememberAsyncImagePainter(Uri.parse(item.uriString)),
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          AndroidView(
            factory = { ctx ->
              VideoView(ctx).apply {
                setVideoURI(Uri.parse(item.uriString))
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                start()
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      if (item.latitude != null && item.longitude != null) {
        Card(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Photo Location", fontWeight = FontWeight.Bold)
              Text("${item.latitude}, ${item.longitude}", style = MaterialTheme.typography.bodySmall)
              if (item.addressHint.isNotBlank()) {
                Text(item.addressHint, style = MaterialTheme.typography.bodySmall, maxLines = 2)
              }
            }
            Button(onClick = {
              val geoUri = Uri.parse("geo:${item.latitude},${item.longitude}?q=${item.latitude},${item.longitude}")
              context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
            }) {
              Text("Open Maps")
            }
          }
        }
      }
    }

    if (showInfo) {
      val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(item.dateAddedSec * 1000L))
      AlertDialog(
        onDismissRequest = { showInfo = false },
        title = { Text("Media Details") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Name: ${item.displayName}")
            Text("Folder: ${item.folderName}")
            Text("Resolution: ${item.width} × ${item.height}")
            Text("Size: ${item.sizeBytes / 1024} KB")
            Text("Captured: $dateStr")
            if (item.latitude != null) Text("Coordinates: ${item.latitude}, ${item.longitude}")
          }
        },
        confirmButton = {
          TextButton(onClick = { showInfo = false }) { Text("Close") }
        },
      )
    }

    if (showDeleteConfirm) {
      AlertDialog(
        onDismissRequest = { showDeleteConfirm = false },
        title = { Text("Delete Media?") },
        text = { Text("Permanently delete ${item.displayName} from your device?") },
        dismissButton = {
          TextButton(onClick = { showDeleteConfirm = false }) {
            Text("Cancel")
          }
        },
        confirmButton = {
          Button(
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
            onClick = {
              showDeleteConfirm = false
              scope.launch {
                val res = viewModel.deleteMediaBatch(listOf(item))
                if (res.systemConsentIntentSender != null) {
                  pendingConsentItems = res.pendingItems
                  deleteConsentLauncher.launch(
                    IntentSenderRequest.Builder(res.systemConsentIntentSender).build(),
                  )
                } else if (item.uriString in res.deletedUris) {
                  onBack()
                }
              }
            },
          ) {
            Text("Delete", color = Color.White)
          }
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMapScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
  onOpenViewer: (MediaItem) -> Unit,
) {
  val context = LocalContext.current
  val items by viewModel.mediaItems.collectAsState()
  val geotagged = remember(items) { items.filter { it.latitude != null && it.longitude != null } }
  var selectedPhoto by remember { mutableStateOf<MediaItem?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Image on Map (${geotagged.size})") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      AndroidView(
        factory = { ctx ->
          Configuration.getInstance().userAgentValue = ctx.packageName
          MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.0)
          }
        },
        update = { map ->
          map.overlays.clear()
          geotagged.forEach { item ->
            val lat = item.latitude ?: return@forEach
            val lng = item.longitude ?: return@forEach
            val marker = Marker(map).apply {
              position = GeoPoint(lat, lng)
              title = item.displayName
              setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
              setOnMarkerClickListener { _, _ ->
                selectedPhoto = item
                true
              }
            }
            map.overlays.add(marker)
          }
          geotagged.firstOrNull()?.let { first ->
            map.controller.setCenter(GeoPoint(first.latitude!!, first.longitude!!))
          }
          map.invalidate()
        },
        modifier = Modifier.fillMaxSize(),
      )

      selectedPhoto?.let { photo ->
        val thumb by produceState<Bitmap?>(initialValue = null, key1 = photo.uriString) {
          value = MediaRepository.loadThumbnailBitmap(context, photo.uriString, photo.isVideo, 180)
        }
        Card(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(12.dp)
            .clickable { onOpenViewer(photo) },
        ) {
          Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (thumb != null) {
              Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
              )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
              Text(photo.displayName, fontWeight = FontWeight.Bold, maxLines = 1)
              Text("${photo.latitude}, ${photo.longitude}", style = MaterialTheme.typography.bodySmall)
              Text("Tap to open full viewer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }
}
