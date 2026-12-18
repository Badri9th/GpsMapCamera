package com.fieldcam.gpsmapcamera.model

import kotlinx.serialization.Serializable

@Serializable
enum class StampTemplateType(val displayName: String, val description: String) {
  ADVANCE("Advance Template", "Full telemetry card with map, weather, sensors, logo & notes"),
  CLASSIC("Classic Template", "Compact classic map thumbnail and address overlay"),
  REPORTING("Reporting Template", "Field reporting layout with customizable tag badge"),
  NAVIGATION_COMPASS("Navigation Compass", "Dual compass dial, azimuth bearing, orientation & AQI"),
  DATE_TIME("DateTime Template", "Bold date, time & day layout with compact location"),
  QR_CODE("Scan Location (QR)", "Scannable QR code linked to coordinates & location"),
}

@Serializable
enum class CoordinateFormat(val label: String) {
  DECIMAL("Decimal (Lat / Long)"),
  DECIMAL_DEG("Decimal with °"),
  DECIMAL_NSEW("Decimal with N/S E/W"),
  DEC_MINS("Deg Dec Mins"),
  DMS_PREFIX("DMS (N dd°mm'ss\")"),
  DMS_SUFFIX("DMS (dd°mm'ss\" N)"),
  UTM("UTM"),
  MGRS_USNG("MGRS / USNG"),
}

@Serializable
enum class MapStyle(val label: String) {
  NORMAL("Standard"),
  SATELLITE("Satellite"),
  TERRAIN("Terrain"),
  HYBRID("Hybrid"),
}

@Serializable
enum class StampPosition(val label: String) {
  TOP("Top"),
  BOTTOM("Bottom"),
}

@Serializable
enum class MapPosition(val label: String) {
  LEFT("Left"),
  RIGHT("Right"),
}

@Serializable
enum class StampSize(val label: String, val scaleFactor: Float) {
  EXTRA_SMALL("Extra Small", 0.80f),
  SMALL("Small", 0.90f),
  MEDIUM("Medium", 1.00f),
  LARGE("Large", 1.15f),
}

@Serializable
enum class StampOrientation(val label: String) {
  AUTOMATIC("Automatic"),
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
}

@Serializable
enum class StampFont(val label: String) {
  SANS_MEDIUM("Modern Sans"),
  MONOSPACE("Monospace Tech"),
  SERIF("Classic Serif"),
  CONDENSED("Condensed Bold"),
}

@Serializable
enum class TempUnit(val label: String, val symbol: String) {
  CELSIUS("Celsius", "°C"),
  FAHRENHEIT("Fahrenheit", "°F"),
}

@Serializable
enum class DistanceUnit(val label: String, val symbol: String) {
  METERS("Meters", "m"),
  FEET("Feet", "ft"),
}

@Serializable
enum class WindUnit(val label: String, val symbol: String) {
  KMH("km/h", "km/h"),
  MPH("mph", "mph"),
  MS("m/s", "m/s"),
  KNOTS("Knots", "kt"),
}

@Serializable
enum class PressureUnit(val label: String, val symbol: String) {
  HPA("hPa", "hPa"),
  MMHG("mmHg", "mmHg"),
  INHG("inHg", "inHg"),
}

@Serializable
enum class ThemeMode(val label: String) {
  SYSTEM("System Default"),
  LIGHT("Light"),
  DARK("Dark"),
}

@Serializable
enum class TouchAction(val label: String) {
  FOCUS("Tap to Focus"),
  CAPTURE("Tap to Capture"),
}

@Serializable
enum class VolumeButtonAction(val label: String) {
  CAPTURE("Photo Capture"),
  VOLUME("System Volume"),
  ZOOM("Camera Zoom"),
}

@Serializable
enum class PhotoQuality(val label: String, val jpegQuality: Int) {
  MAX("Max (100%)", 100),
  HIGH("High (95%)", 95),
  MEDIUM("Medium (78%)", 78),
  LOW("Low (55%)", 55),
}

@Serializable
enum class VideoQualityOption(val label: String) {
  UHD("UHD (4K)"),
  FHD("FHD (1080p)"),
  HD("HD (720p)"),
  SD("SD (480p)"),
}

@Serializable
enum class GridMode(val label: String) {
  NONE("Off"),
  RULE_OF_THIRDS("3×3 Grid"),
  FOUR_BY_FOUR("4×4 Grid"),
}

@Serializable
enum class CameraAspectRatio(val label: String, val ratio: Float) {
  RATIO_4_3("4:3", 4f / 3f),
  RATIO_16_9("16:9", 16f / 9f),
  RATIO_1_1("1:1", 1f),
}

@Serializable
enum class CameraFilter(val label: String) {
  NORMAL("Normal"),
  BW("B&W"),
  SEPIA("Sepia"),
  VIVID("Vivid"),
  COOL("Cool"),
  WARM("Warm"),
  VINTAGE("Vintage"),
  HIGH_CONTRAST("Contrast"),
}

@Serializable
enum class FileNameTokenType(val label: String) {
  DATE_TIME("Date & Time"),
  SEQUENCE("Sequence #"),
  CUSTOM_1("Custom Name 1"),
  CUSTOM_2("Custom Name 2"),
  CUSTOM_3("Custom Name 3"),
  ADDRESS("Address"),
  LAT_LONG("Lat / Long"),
  PLUS_CODE("Plus Code"),
  TIMEZONE("Time Zone"),
  NOTE("Note / Hashtag"),
}

@Serializable
data class FileNameToken(
  val type: FileNameTokenType,
  val enabled: Boolean = true,
)

@Serializable
data class FileNameConfig(
  val prefix: String = "IMG",
  val suffix: String = "",
  val custom1: String = "Site",
  val custom2: String = "",
  val custom3: String = "",
  val sequenceNumber: Int = 1,
  val includeAddrLine1: Boolean = false,
  val includeCity: Boolean = true,
  val includeState: Boolean = false,
  val includeCountry: Boolean = false,
  val includeLatLngDecimal: Boolean = true,
  val includeLatLngDms: Boolean = false,
  val tokens: List<FileNameToken> = listOf(
    FileNameToken(FileNameTokenType.DATE_TIME, true),
    FileNameToken(FileNameTokenType.SEQUENCE, true),
    FileNameToken(FileNameTokenType.ADDRESS, false),
    FileNameToken(FileNameTokenType.LAT_LONG, false),
    FileNameToken(FileNameTokenType.PLUS_CODE, false),
    FileNameToken(FileNameTokenType.CUSTOM_1, false),
    FileNameToken(FileNameTokenType.CUSTOM_2, false),
    FileNameToken(FileNameTokenType.CUSTOM_3, false),
    FileNameToken(FileNameTokenType.TIMEZONE, false),
    FileNameToken(FileNameTokenType.NOTE, false),
  ),
)

@Serializable
data class StampConfig(
  val template: StampTemplateType = StampTemplateType.ADVANCE,
  val position: StampPosition = StampPosition.BOTTOM,
  val orientation: StampOrientation = StampOrientation.AUTOMATIC,
  val size: StampSize = StampSize.MEDIUM,
  val stampScalePercent: Int = 100,
  val stampWidthPercent: Int = 100,
  val stampPaddingPercent: Int = 100,
  val stampLineSpacingPercent: Int = 100,
  val stampCornerPercent: Int = 100,
  val stampMarginPercent: Int = 100,
  val font: StampFont = StampFont.SANS_MEDIUM,
  val bgColorArgb: Long = 0xCC111827,
  val textColorArgb: Long = 0xFFFFFFFF,
  val accentColorArgb: Long = 0xFF38BDF8,
  val mapStyle: MapStyle = MapStyle.NORMAL,
  val mapPosition: MapPosition = MapPosition.LEFT,
  val mapZoom: Int = 15,
  val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL_DEG,
  val fullPlusCode: Boolean = true,
  val dateFormatPattern: String = "dd/MM/yyyy hh:mm a",
  val use24Hour: Boolean = false,
  val tempUnit: TempUnit = TempUnit.CELSIUS,
  val distanceUnit: DistanceUnit = DistanceUnit.METERS,
  val windUnit: WindUnit = WindUnit.KMH,
  val pressureUnit: PressureUnit = PressureUnit.HPA,

  // Field toggles
  val showMap: Boolean = true,
  val showFullAddress: Boolean = true,
  val showShortAddress: Boolean = true,
  val showCountryFlag: Boolean = true,
  val showLatLng: Boolean = true,
  val showPlusCode: Boolean = false,
  val showDateTime: Boolean = true,
  val showTimezone: Boolean = false,
  val showWeather: Boolean = true,
  val showHumidity: Boolean = true,
  val showWind: Boolean = true,
  val showPressure: Boolean = false,
  val showAqi: Boolean = false,
  val showAltitude: Boolean = true,
  val showAccuracy: Boolean = true,
  val showCompass: Boolean = true,
  val showAzimuth: Boolean = false,
  val showMagneticField: Boolean = false,
  val showSoundLevel: Boolean = false,
  val showNote: Boolean = true,
  val showPersonName: Boolean = false,
  val showContactNumber: Boolean = false,
  val showSequenceNumber: Boolean = false,
  val showCameraIndicator: Boolean = false,
  val showReportingTag: Boolean = true,
  val showLogo: Boolean = false,
  val showWatermark: Boolean = true,

  // User custom values
  val noteText: String = "",
  val personName: String = "",
  val contactNumber: String = "",
  val reportingTag: String = "INSPECTION",
  val reportingTagBgArgb: Long = 0xFF0EA5E9,
  val logoPath: String = "",
  val textLogoTitle: String = "",
  val stampSequenceCounter: Int = 1,
) {
  val effectiveScaleFactor: Float
    get() = (stampScalePercent.coerceIn(50, 180)) / 100f

  val bgAlphaPercent: Int
    get() = ((((bgColorArgb ushr 24) and 0xFFL) * 100L) / 255L).toInt().coerceIn(0, 100)
}

@Serializable
data class SavedLocation(
  val id: String,
  val title: String,
  val line1Address: String,
  val city: String,
  val state: String,
  val country: String,
  val pincode: String = "",
  val latitude: Double,
  val longitude: Double,
  val radiusMeters: Int = 100,
  val enforceGeofence: Boolean = false,
  val usePinCoordinates: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class NotePreset(
  val id: String,
  val title: String,
  val content: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ProjectProfile(
  val id: String,
  val name: String,
  val folderName: String,
  val noteText: String = "",
  val reportingTag: String = "INSPECTION",
  val template: StampTemplateType = StampTemplateType.ADVANCE,
  val logoPath: String = "",
  val textLogoTitle: String = "",
  val savedLocationId: String? = null,
)

fun defaultProjectProfiles(): List<ProjectProfile> = listOf(
  ProjectProfile(
    id = "prof_site_survey",
    name = "Site Survey",
    folderName = "Site Survey",
    noteText = "#SiteSurvey",
    reportingTag = "SITE SURVEY",
    template = StampTemplateType.ADVANCE,
  ),
  ProjectProfile(
    id = "prof_inspection",
    name = "Field Inspection",
    folderName = "Inspection",
    noteText = "#Inspection",
    reportingTag = "INSPECTION",
    template = StampTemplateType.REPORTING,
  ),
  ProjectProfile(
    id = "prof_general",
    name = "Daily Log",
    folderName = "GPS Map Camera",
    noteText = "",
    reportingTag = "LOG",
    template = StampTemplateType.CLASSIC,
  ),
)

@Serializable
data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val activeFolderName: String = "GPS Map Camera",
  val customFolders: List<String> = listOf("GPS Map Camera", "Site Survey", "Inspection"),
  val touchAction: TouchAction = TouchAction.FOCUS,
  val volumeButtonAction: VolumeButtonAction = VolumeButtonAction.CAPTURE,
  val photoQuality: PhotoQuality = PhotoQuality.HIGH,
  val customJpegQuality: Int? = null,
  val backPhotoResolutionKey: String = "AUTO",
  val frontPhotoResolutionKey: String = "AUTO",
  val videoQuality: VideoQualityOption = VideoQualityOption.FHD,
  val videoFps: Int = 0,
  val gridMode: GridMode = GridMode.NONE,
  val aspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_4_3,
  val timerSeconds: Int = 0,
  val activeFilter: CameraFilter = CameraFilter.NORMAL,
  val evIndex: Int = 0,
  val isEvLocked: Boolean = false,
  val brightnessOffset: Float = 0f,
  val isBrightnessLocked: Boolean = false,
  val mirrorFrontCamera: Boolean = false,
  val saveOriginalPhoto: Boolean = false,
  val askNoteAfterCapture: Boolean = false,
  val quickShareAfterCapture: Boolean = false,
  val showCameraLevel: Boolean = true,
  val qrScanEnabled: Boolean = false,
  val videoWithVoice: Boolean = true,
  val autoCheckUpdates: Boolean = true,
  val selectedManualLocationId: String? = null,
  val activeProfileId: String? = null,
  val projectProfiles: List<ProjectProfile> = defaultProjectProfiles(),
  val stampConfig: StampConfig = StampConfig(),
  val fileNameConfig: FileNameConfig = FileNameConfig(),
) {
  val effectiveJpegQuality: Int
    get() = (customJpegQuality ?: photoQuality.jpegQuality).coerceIn(50, 100)
}

data class LiveLocationState(
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val altitudeMeters: Double = 0.0,
  val accuracyMeters: Float = 0f,
  val hasFix: Boolean = false,
  val isMockLocation: Boolean = false,
  val line1Address: String = "Acquiring GPS signal…",
  val city: String = "",
  val state: String = "",
  val country: String = "",
  val countryCode: String = "",
  val pincode: String = "",
) {
  val shortAddress: String
    get() = listOf(city, state, country).filter { it.isNotBlank() }.joinToString(", ")

  val fullAddress: String
    get() = listOf(line1Address, city, state, pincode, country).filter { it.isNotBlank() }.joinToString(", ")
}

data class WeatherState(
  val temperatureC: Float? = null,
  val humidityPercent: Int? = null,
  val windSpeedMs: Float? = null,
  val pressureHpa: Float? = null,
  val weatherLabel: String = "--",
  val weatherCode: Int = -1,
  val aqiValue: Int? = null,
  val lastUpdatedMs: Long = 0L,
)

data class SensorState(
  val azimuthDeg: Float = 0f,
  val compassCardinal: String = "N",
  val magneticFieldUt: Float = 0f,
  val rollDeg: Float = 0f,
  val pitchDeg: Float = 0f,
  val soundDb: Float = 0f,
)

data class ResolvedStampLocation(
  val latitude: Double,
  val longitude: Double,
  val fullAddress: String,
  val shortAddress: String,
  val city: String,
  val state: String,
  val country: String,
  val countryCode: String,
  val isManualInRange: Boolean = false,
  val manualTitle: String? = null,
)

data class MediaItem(
  val id: Long,
  val uriString: String,
  val displayName: String,
  val folderName: String,
  val isVideo: Boolean,
  val dateAddedSec: Long,
  val sizeBytes: Long,
  val width: Int,
  val height: Int,
  val latitude: Double?,
  val longitude: Double?,
  val addressHint: String = "",
)

@Serializable
data class BackupPayload(
  val version: Int = 1,
  val locations: List<SavedLocation> = emptyList(),
  val notes: List<NotePreset> = emptyList(),
)
