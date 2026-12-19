package com.fieldcam.gpsmapcamera.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fieldcam.gpsmapcamera.BuildConfig
import com.fieldcam.gpsmapcamera.data.AppUpdateManager
import com.fieldcam.gpsmapcamera.data.AppVersionManifest
import com.fieldcam.gpsmapcamera.data.BackupCrypto
import com.fieldcam.gpsmapcamera.data.CoordinateConverter
import com.fieldcam.gpsmapcamera.data.DeleteBatchResult
import com.fieldcam.gpsmapcamera.data.LocationWeatherManager
import com.fieldcam.gpsmapcamera.data.MediaRepository
import com.fieldcam.gpsmapcamera.data.SensorTelemetryManager
import com.fieldcam.gpsmapcamera.data.SettingsRepository
import com.fieldcam.gpsmapcamera.export.BeforeAfterPair
import com.fieldcam.gpsmapcamera.export.BeforeAfterReportConfig
import com.fieldcam.gpsmapcamera.export.PdfReportConfig
import com.fieldcam.gpsmapcamera.export.ReportGenerators
import com.fieldcam.gpsmapcamera.model.AppSettings
import com.fieldcam.gpsmapcamera.model.BackupPayload
import com.fieldcam.gpsmapcamera.model.LiveLocationState
import com.fieldcam.gpsmapcamera.model.MediaItem
import com.fieldcam.gpsmapcamera.model.NotePreset
import com.fieldcam.gpsmapcamera.model.ProjectProfile
import com.fieldcam.gpsmapcamera.model.ResolvedStampLocation
import com.fieldcam.gpsmapcamera.model.SavedLocation
import com.fieldcam.gpsmapcamera.model.SensorState
import com.fieldcam.gpsmapcamera.model.StampConfig
import com.fieldcam.gpsmapcamera.model.WeatherState
import com.fieldcam.gpsmapcamera.stamp.MiniMapFetcher
import com.fieldcam.gpsmapcamera.stamp.StampBitmapRenderer
import com.fieldcam.gpsmapcamera.stamp.TelemetryFormatter
import com.fieldcam.gpsmapcamera.stamp.VideoStampProcessor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class UpdateUiState(
  val checking: Boolean = false,
  val downloading: Boolean = false,
  val downloadProgress: Int = 0,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val availableUpdate: AppVersionManifest? = null,
  val downloadedApkPath: String? = null,
  val showStartupDialog: Boolean = false,
  val statusText: String = "Installed v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
  val errorMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  val settingsRepo = SettingsRepository(application)
  val locationManager = LocationWeatherManager(application)
  val sensorManager = SensorTelemetryManager(application)

  val settings: StateFlow<AppSettings> = settingsRepo.settings
  val savedLocations: StateFlow<List<SavedLocation>> = settingsRepo.savedLocations
  val notes: StateFlow<List<NotePreset>> = settingsRepo.notes
  val liveLocation: StateFlow<LiveLocationState> = locationManager.location
  val weather: StateFlow<WeatherState> = locationManager.weather
  val sensors: StateFlow<SensorState> = sensorManager.sensors

  val resolvedLocation: StateFlow<ResolvedStampLocation> = combine(
    liveLocation,
    savedLocations,
    settings,
  ) { live, saved, cfg ->
    TelemetryFormatter.resolveLocation(live, saved, cfg.selectedManualLocationId)
  }.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    ResolvedStampLocation(0.0, 0.0, "Acquiring GPS signal…", "Acquiring GPS…", "", "", "", ""),
  )

  private val _miniMapBitmap = MutableStateFlow<Bitmap?>(null)
  val miniMapBitmap: StateFlow<Bitmap?> = _miniMapBitmap.asStateFlow()

  private val _mediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
  val mediaItems: StateFlow<List<MediaItem>> = _mediaItems.asStateFlow()

  private val _lastCapturedUri = MutableStateFlow<Uri?>(null)
  val lastCapturedUri: StateFlow<Uri?> = _lastCapturedUri.asStateFlow()

  private val _lastThumbnail = MutableStateFlow<Bitmap?>(null)
  val lastThumbnail: StateFlow<Bitmap?> = _lastThumbnail.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _qrDetected = MutableStateFlow<String?>(null)
  val qrDetected: StateFlow<String?> = _qrDetected.asStateFlow()

  private val _pendingPostCaptureNotePrompt = MutableStateFlow(false)
  val pendingPostCaptureNotePrompt: StateFlow<Boolean> = _pendingPostCaptureNotePrompt.asStateFlow()

  private val _pendingQuickShareUri = MutableStateFlow<Uri?>(null)
  val pendingQuickShareUri: StateFlow<Uri?> = _pendingQuickShareUri.asStateFlow()

  private val _updateState = MutableStateFlow(UpdateUiState())
  val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

  private var hasAutoCheckedUpdates = false
  private var dismissedUpdateVersionCode = -1

  private var lastMapLat = 0.0
  private var lastMapLng = 0.0
  private var lastMapStyleName = ""
  private var lastMapZoom = -1

  init {
    viewModelScope.launch {
      combine(resolvedLocation, settings) { loc, cfg ->
        Triple(loc, cfg.stampConfig.mapStyle, cfg.stampConfig.mapZoom)
      }.collect { (loc, style, zoom) ->
        if (loc.latitude != 0.0 || loc.longitude != 0.0) {
          val dist = CoordinateConverter.distanceMeters(lastMapLat, lastMapLng, loc.latitude, loc.longitude)
          if (dist > 40f || style.name != lastMapStyleName || zoom != lastMapZoom || _miniMapBitmap.value == null) {
            lastMapLat = loc.latitude
            lastMapLng = loc.longitude
            lastMapStyleName = style.name
            lastMapZoom = zoom
            _miniMapBitmap.value = MiniMapFetcher.fetchMapThumbnail(
              loc.latitude, loc.longitude, zoom, style, getApplication()
            )
          }
        }
      }
    }
  }

  fun startTelemetry(hasLocationPerm: Boolean, hasAudioPerm: Boolean) {
    if (hasLocationPerm) locationManager.startTracking()
    sensorManager.start(enableSoundMeter = hasAudioPerm && settings.value.stampConfig.showSoundLevel)
  }

  fun stopTelemetry() {
    locationManager.stopTracking()
    sensorManager.stop()
  }

  fun refreshMedia() {
    viewModelScope.launch {
      val list = MediaRepository.loadCapturedMedia(getApplication())
      _mediaItems.value = list
      val latest = list.firstOrNull()
      if (latest != null) {
        _lastCapturedUri.value = Uri.parse(latest.uriString)
        _lastThumbnail.value = MediaRepository.loadThumbnailBitmap(getApplication(), latest.uriString, latest.isVideo, 200)
      } else {
        _lastCapturedUri.value = null
        _lastThumbnail.value = null
      }
    }
  }

  private suspend fun handleSavedPhoto(saved: Uri?, successMessage: String) {
    if (saved != null) {
      _lastCapturedUri.value = saved
      _lastThumbnail.value = MediaRepository.loadThumbnailBitmap(getApplication(), saved.toString(), false, 200)
      settingsRepo.incrementFileSequence()
      settingsRepo.incrementStampSequence()
      refreshMedia()
      _statusBanner.value = successMessage
      if (settings.value.askNoteAfterCapture) {
        _pendingPostCaptureNotePrompt.value = true
      }
      if (settings.value.quickShareAfterCapture) {
        _pendingQuickShareUri.value = saved
      }
    } else {
      _statusBanner.value = "Failed to save photo"
    }
  }

  fun onRawPhotoCaptured(rawFile: File, isFrontCamera: Boolean, deviceStepDeg: Int = 0) {
    viewModelScope.launch {
      val saved = StampBitmapRenderer.processAndSaveCapturedPhoto(
        context = getApplication(),
        rawFile = rawFile,
        settings = settings.value,
        live = liveLocation.value,
        resolvedLoc = resolvedLocation.value,
        weather = weather.value,
        sensors = sensors.value,
        isFrontCamera = isFrontCamera,
        deviceStepDeg = deviceStepDeg,
      )
      handleSavedPhoto(saved, "Saved geotagged photo")
    }
  }

  fun onVideoSnapshotCaptured(frameBitmap: Bitmap, isFrontCamera: Boolean, deviceStepDeg: Int = 0) {
    viewModelScope.launch {
      val saved = StampBitmapRenderer.processAndSaveVideoSnapshot(
        context = getApplication(),
        frameBitmap = frameBitmap,
        settings = settings.value,
        live = liveLocation.value,
        resolvedLoc = resolvedLocation.value,
        weather = weather.value,
        sensors = sensors.value,
        isFrontCamera = isFrontCamera,
        deviceStepDeg = deviceStepDeg,
      )
      handleSavedPhoto(saved, "Video snapshot saved")
    }
  }

  fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsRepo.updateSettings(transform)

  fun updateStampConfig(transform: (StampConfig) -> StampConfig) {
    settingsRepo.updateSettings { it.copy(stampConfig = transform(it.stampConfig)) }
    val showSound = settings.value.stampConfig.showSoundLevel
    if (showSound) sensorManager.startSoundMeter() else sensorManager.stopSoundMeter()
  }

  fun applyProjectProfile(profile: ProjectProfile) {
    updateSettings { cur ->
      val nextFolders = if (profile.folderName.isNotBlank() && profile.folderName !in cur.customFolders) {
        cur.customFolders + profile.folderName
      } else {
        cur.customFolders
      }
      cur.copy(
        activeProfileId = profile.id,
        activeFolderName = profile.folderName.ifBlank { cur.activeFolderName },
        customFolders = nextFolders,
        selectedManualLocationId = profile.savedLocationId ?: cur.selectedManualLocationId,
        stampConfig = cur.stampConfig.copy(
          template = profile.template,
          noteText = profile.noteText,
          showNote = profile.noteText.isNotBlank(),
          reportingTag = profile.reportingTag.ifBlank { cur.stampConfig.reportingTag },
          logoPath = profile.logoPath.ifBlank { cur.stampConfig.logoPath },
          textLogoTitle = profile.textLogoTitle.ifBlank { cur.stampConfig.textLogoTitle },
          showLogo = profile.logoPath.isNotBlank() || profile.textLogoTitle.isNotBlank() || cur.stampConfig.showLogo,
        ),
      )
    }
    _statusBanner.value = "Profile: ${profile.name}"
  }

  fun saveCurrentAsProfile(profileName: String) {
    val cleanName = profileName.trim().ifBlank { "Site Profile" }
    val cur = settings.value
    val profile = ProjectProfile(
      id = java.util.UUID.randomUUID().toString(),
      name = cleanName,
      folderName = cur.activeFolderName,
      noteText = cur.stampConfig.noteText,
      reportingTag = cur.stampConfig.reportingTag,
      template = cur.stampConfig.template,
      logoPath = cur.stampConfig.logoPath,
      textLogoTitle = cur.stampConfig.textLogoTitle,
      savedLocationId = cur.selectedManualLocationId,
    )
    updateSettings {
      it.copy(
        activeProfileId = profile.id,
        projectProfiles = listOf(profile) + it.projectProfiles,
      )
    }
    _statusBanner.value = "Saved profile: $cleanName"
  }

  fun deleteProjectProfile(profileId: String) {
    updateSettings { cur ->
      cur.copy(
        activeProfileId = if (cur.activeProfileId == profileId) null else cur.activeProfileId,
        projectProfiles = cur.projectProfiles.filterNot { it.id == profileId },
      )
    }
  }

  fun dismissPostCaptureNotePrompt() {
    _pendingPostCaptureNotePrompt.value = false
  }

  fun consumeQuickShareUri() {
    _pendingQuickShareUri.value = null
  }

  fun clearBanner() {
    _statusBanner.value = null
  }

  fun setQrDetected(value: String?) {
    _qrDetected.value = value
  }

  fun setBanner(msg: String) {
    _statusBanner.value = msg
  }

  suspend fun deleteMediaBatch(items: List<MediaItem>): DeleteBatchResult {
    val res = MediaRepository.deleteMediaBatch(getApplication(), items)
    if (res.deletedUris.isNotEmpty()) {
      _mediaItems.value = _mediaItems.value.filterNot { it.uriString in res.deletedUris }
    }
    if (res.systemConsentIntentSender == null) {
      refreshMedia()
      delay(350)
      refreshMedia()
      _statusBanner.value = if (res.deletedUris.isNotEmpty()) {
        "Deleted ${res.deletedUris.size} item(s)"
      } else {
        "Unable to delete selected item(s)"
      }
    }
    return res
  }

  fun finishConsentDelete(pendingItems: List<MediaItem>, approved: Boolean) {
    viewModelScope.launch {
      if (approved) {
        val uris = pendingItems.map { it.uriString }.toSet()
        _mediaItems.value = _mediaItems.value.filterNot { it.uriString in uris }
        refreshMedia()
        delay(350)
        refreshMedia()
        _statusBanner.value = "Deleted ${pendingItems.size} item(s)"
      } else {
        refreshMedia()
        _statusBanner.value = "Delete cancelled"
      }
    }
  }

  fun deleteMedia(item: MediaItem) {
    viewModelScope.launch {
      deleteMediaBatch(listOf(item))
    }
  }

  fun deleteMultipleMedia(items: List<MediaItem>) {
    viewModelScope.launch {
      deleteMediaBatch(items)
    }
  }

  fun exportBackupBytes(): ByteArray {
    val payload = BackupPayload(
      locations = savedLocations.value,
      notes = notes.value,
    )
    return BackupCrypto.encrypt(payload)
  }

  fun importBackupBytes(bytes: ByteArray): String {
    val payload = BackupCrypto.decrypt(bytes) ?: return "Invalid or corrupted .gmc backup file"
    val (locsAdded, notesAdded) = settingsRepo.mergeBackup(payload.locations, payload.notes)
    return "Imported $locsAdded locations and $notesAdded notes"
  }

  suspend fun resolveCoordinatesToLocation(lat: Double, lng: Double): ResolvedStampLocation {
    val addr = locationManager.reverseGeocode(lat, lng)
    return TelemetryFormatter.addressToResolvedLocation(lat, lng, addr)
  }

  suspend fun stampGalleryPhoto(
    sourceUri: Uri,
    stampConfig: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
  ): Uri? {
    val saved = StampBitmapRenderer.stampExistingPhoto(
      context = getApplication(),
      sourceUri = sourceUri,
      settings = settings.value,
      stampConfig = stampConfig,
      resolvedLoc = resolvedLoc,
      timestampMs = timestampMs,
      live = liveLocation.value,
      weather = weather.value,
      sensors = sensors.value,
    )
    if (saved != null) {
      _lastCapturedUri.value = saved
      _lastThumbnail.value = MediaRepository.loadThumbnailBitmap(getApplication(), saved.toString(), false, 200)
      settingsRepo.incrementFileSequence()
      settingsRepo.incrementStampSequence()
      refreshMedia()
      _statusBanner.value = "Saved GPS-stamped photo"
    } else {
      _statusBanner.value = "Failed to stamp selected photo"
    }
    return saved
  }

  suspend fun stampGalleryVideo(
    sourceUri: Uri,
    stampConfig: StampConfig,
    resolvedLoc: ResolvedStampLocation,
    timestampMs: Long,
    onProgress: (Int) -> Unit = {},
  ): Uri? {
    val saved = VideoStampProcessor.stampExistingVideo(
      context = getApplication(),
      sourceUri = sourceUri,
      settings = settings.value,
      stampConfig = stampConfig,
      resolvedLoc = resolvedLoc,
      timestampMs = timestampMs,
      live = liveLocation.value,
      weather = weather.value,
      sensors = sensors.value,
      onProgress = onProgress,
    )
    if (saved != null) {
      _lastCapturedUri.value = saved
      _lastThumbnail.value = MediaRepository.loadThumbnailBitmap(getApplication(), saved.toString(), true, 200)
      settingsRepo.incrementFileSequence()
      settingsRepo.incrementStampSequence()
      refreshMedia()
      _statusBanner.value = "Saved GPS-stamped video"
    } else {
      _statusBanner.value = "Failed to stamp selected video"
    }
    return saved
  }

  suspend fun generatePhotoPdf(photos: List<MediaItem>, cfg: PdfReportConfig): Uri? =
    ReportGenerators.generatePhotoPdf(getApplication(), photos, cfg)

  suspend fun generateBeforeAfterPdf(pairs: List<BeforeAfterPair>, cfg: BeforeAfterReportConfig): Uri? =
    ReportGenerators.generateBeforeAfterPdf(getApplication(), pairs, cfg)

  suspend fun exportKmlOrKmz(
    photos: List<MediaItem>,
    title: String,
    asKmz: Boolean,
    includeRoute: Boolean,
    includeAddrTime: Boolean,
  ): Uri? = ReportGenerators.exportKmlOrKmz(
    getApplication(),
    photos,
    title,
    asKmz,
    includeRoute,
    includeAddrTime,
  )

  fun checkForUpdates(manual: Boolean = false) {
    if (!manual && hasAutoCheckedUpdates) return
    if (_updateState.value.checking || _updateState.value.downloading) return
    hasAutoCheckedUpdates = true

    viewModelScope.launch {
      _updateState.value = _updateState.value.copy(
        checking = true,
        errorMessage = null,
        statusText = "Checking for updates…",
      )
      val res = AppUpdateManager.checkForUpdate(BuildConfig.VERSION_CODE)
      val manifest = res.manifest
      if (res.updateAvailable && manifest != null) {
        val shouldPopup = if (manual) false else manifest.versionCode != dismissedUpdateVersionCode
        _updateState.value = _updateState.value.copy(
          checking = false,
          availableUpdate = manifest,
          showStartupDialog = shouldPopup,
          statusText = "Update available: v${manifest.versionName} (Build ${manifest.versionCode})",
          errorMessage = null,
        )
      } else if (res.errorMessage != null) {
        _updateState.value = _updateState.value.copy(
          checking = false,
          errorMessage = res.errorMessage,
          statusText = if (manual) "Check failed: ${res.errorMessage}" else "Installed v${BuildConfig.VERSION_NAME}",
        )
      } else {
        _updateState.value = _updateState.value.copy(
          checking = false,
          availableUpdate = null,
          showStartupDialog = false,
          errorMessage = null,
          statusText = "Up to date (v${BuildConfig.VERSION_NAME})",
        )
        if (manual) {
          _statusBanner.value = "App is up to date (v${BuildConfig.VERSION_NAME})"
        }
      }
    }
  }

  fun dismissUpdatePopup() {
    dismissedUpdateVersionCode = _updateState.value.availableUpdate?.versionCode ?: -1
    _updateState.value = _updateState.value.copy(showStartupDialog = false)
  }

  fun downloadAndInstallUpdate(onReadyToInstall: (File) -> Unit) {
    val manifest = _updateState.value.availableUpdate ?: return
    if (_updateState.value.downloading) return

    val existing = _updateState.value.downloadedApkPath?.let(::File)?.takeIf { it.exists() && it.length() > 1_000_000L }
    if (existing != null) {
      onReadyToInstall(existing)
      return
    }

    viewModelScope.launch {
      _updateState.value = _updateState.value.copy(
        downloading = true,
        downloadProgress = 0,
        downloadedBytes = 0L,
        totalBytes = 0L,
        errorMessage = null,
        statusText = "Downloading v${manifest.versionName}…",
      )
      val res = AppUpdateManager.downloadApk(
        context = getApplication(),
        apkUrl = manifest.apkUrl,
      ) { pct, dlBytes, totalBytes ->
        _updateState.value = _updateState.value.copy(
          downloadProgress = pct,
          downloadedBytes = dlBytes,
          totalBytes = totalBytes,
        )
      }
      res.onSuccess { file ->
        _updateState.value = _updateState.value.copy(
          downloading = false,
          downloadProgress = 100,
          downloadedApkPath = file.absolutePath,
          statusText = "Ready to install v${manifest.versionName}",
          errorMessage = null,
        )
        onReadyToInstall(file)
      }.onFailure { err ->
        _updateState.value = _updateState.value.copy(
          downloading = false,
          errorMessage = err.message ?: "Download failed",
          statusText = "Download failed",
        )
      }
    }
  }
}
