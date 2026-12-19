package com.fieldcam.gpsmapcamera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import org.osmdroid.config.Configuration
import java.io.File
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.fieldcam.gpsmapcamera.model.MediaItem
import com.fieldcam.gpsmapcamera.model.SavedLocation
import com.fieldcam.gpsmapcamera.ui.MainViewModel
import com.fieldcam.gpsmapcamera.ui.screens.AddGpsStampScreen
import com.fieldcam.gpsmapcamera.ui.screens.AddLocationScreen
import com.fieldcam.gpsmapcamera.ui.screens.CameraScreen
import com.fieldcam.gpsmapcamera.ui.screens.GalleryScreen
import com.fieldcam.gpsmapcamera.ui.screens.LocationScreen
import com.fieldcam.gpsmapcamera.ui.screens.MediaViewerScreen
import com.fieldcam.gpsmapcamera.ui.screens.PhotoMapScreen
import com.fieldcam.gpsmapcamera.ui.screens.ReportsScreen
import com.fieldcam.gpsmapcamera.ui.screens.SettingsScreen
import com.fieldcam.gpsmapcamera.ui.screens.TemplateCustomizationScreen
import com.fieldcam.gpsmapcamera.ui.screens.TemplateSelectionScreen
import com.fieldcam.gpsmapcamera.ui.theme.GpsMapCameraTheme

class MainActivity : ComponentActivity() {
  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    runCatching {
      val osmCfg = Configuration.getInstance()
      osmCfg.userAgentValue = packageName
      val osmBase = File(filesDir, "osmdroid").apply { mkdirs() }
      osmCfg.osmdroidBasePath = osmBase
      osmCfg.osmdroidTileCache = File(osmBase, "tiles").apply { mkdirs() }
      osmCfg.tileFileSystemCacheMaxBytes = 150L * 1024L * 1024L
    }
    enableEdgeToEdge()
    setContent {
      val settings by viewModel.settings.collectAsState()
      var selectedMediaItem by remember { mutableStateOf<MediaItem?>(null) }
      var editingSavedLocation by remember { mutableStateOf<SavedLocation?>(null) }

      GpsMapCameraTheme(themeMode = settings.themeMode) {
        val navController = rememberNavController()
        NavHost(navController = navController, startDestination = "camera") {
          composable("camera") {
            CameraScreen(
              viewModel = viewModel,
              onOpenLocations = { navController.navigate("locations") },
              onOpenTemplates = { navController.navigate("templates") },
              onOpenGallery = { navController.navigate("gallery") },
              onOpenReports = { navController.navigate("reports") },
              onOpenSettings = { navController.navigate("settings") },
              onOpenAddGpsStamp = { navController.navigate("add_gps_stamp") },
            )
          }
          composable("add_gps_stamp") {
            AddGpsStampScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
              onOpenGallery = {
                navController.navigate("gallery") {
                  popUpTo("camera")
                }
              },
            )
          }
          composable("templates") {
            TemplateSelectionScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
              onCustomize = { navController.navigate("template_customize") },
            )
          }
          composable("template_customize") {
            TemplateCustomizationScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
            )
          }
          composable("locations") {
            LocationScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
              onAddManualLocation = {
                editingSavedLocation = null
                navController.navigate("add_location")
              },
              onEditManualLocation = { loc ->
                editingSavedLocation = loc
                navController.navigate("add_location")
              },
            )
          }
          composable("add_location") {
            AddLocationScreen(
              viewModel = viewModel,
              existingLocation = editingSavedLocation,
              onBack = {
                editingSavedLocation = null
                navController.popBackStack()
              },
            )
          }
          composable("gallery") {
            GalleryScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
              onOpenViewer = { item ->
                selectedMediaItem = item
                navController.navigate("viewer")
              },
              onOpenPhotoMap = { navController.navigate("photo_map") },
            )
          }
          composable("viewer") {
            val item = selectedMediaItem
            if (item != null) {
              MediaViewerScreen(
                item = item,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
              )
            }
          }
          composable("photo_map") {
            PhotoMapScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
              onOpenViewer = { item ->
                selectedMediaItem = item
                navController.navigate("viewer")
              },
            )
          }
          composable("reports") {
            ReportsScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
            )
          }
          composable("settings") {
            SettingsScreen(
              viewModel = viewModel,
              onBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }

  override fun onStop() {
    super.onStop()
    viewModel.stopTelemetry()
  }
}
