# GPS Map Camera

![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![CameraX](https://img.shields.io/badge/CameraX-1.4.2-0F9D58)
[![Release](https://img.shields.io/github/v/release/Badri9th/GpsMapCamera)](https://github.com/Badri9th/GpsMapCamera/releases)

A native Android **GPS Map Camera** built with **Kotlin**, **Jetpack Compose**, and **CameraX** for field surveys, construction inspections, property documentation, and engineering verification. Capture photos and videos embedded with live GPS coordinates, maps, weather, compass telemetry, project stamps, and exportable reports.

---

## Key Features

### Camera & Video Capture
- **Real-Time & Burned-In GPS Stamps:** Live on-screen stamp preview with automatic high-resolution JPEG stamping (`Bitmap` renderer) and real-time `OverlayEffect` burning onto MP4 video recordings.
- **Hardware Spec Auto-Detection:** Queries Camera2 / CameraX per lens (`Back` & `Front`), including `getHighResolutionOutputSizes` (e.g., 13 MP / 48 MP / 50 MP modes), device-supported video qualities (`UHD 4K`, `FHD 1080p`, `HD 720p`, `SD 480p`), and supported frame rates (`Auto / 24 / 30 / 60 FPS`).
- **Pro Camera Controls:**
  - **Pause / Resume Video Recording** & **Snap Stamped Photo While Recording** without stopping the video.
  - **Ultrawide / Zoom Preset Pills** (`0.6x`–`Max` dynamically based on device hardware) + smooth **Pinch-to-Zoom**.
  - **Horizontal Aspect Ratio Menu** (`4:3`, `16:9`, `1:1`) & separated **Photo Resolution** + **50%–100% JPEG Quality** controls.
  - **Tap-to-Focus Reticle with Flash Assist** (glows LED torch during focus when Flash is `On`), **No-Flicker Live Flash Switching**, Exposure (EV) & Brightness locks, FX Filters (`B&W`, `Sepia`, `Vivid`, `Warm`, `Cool`, `Vintage`, `Contrast`), 3×3 / 4×4 Grids, Shutter Timer, Horizon Level, and QR Scanner.

### Stamp Templates & Customization
- **6 Stamp Templates:** Classic, Advance, Field Reporting, Minimal, Navigation Compass, and QR Verification Code.
- **Cross-Device Consistent Scaling:** Display-density and DPI-normalized sizing so stamps look proportional across different screen sizes and resolutions, plus black background width, padding, line spacing, corner radius, opacity, margin, custom logos, and inspector notes.

### Location, Offline Maps & Telemetry
- **Interactive Manual Address & Geofencing:** Pin locations directly by tapping/dragging on OpenStreetMap (`OSMDroid`) or centering the map crosshair, save a reusable site list, optionally lock within a geofence radius, or override/keep live coordinates.
- **Offline Map Cache & Weather:** Cached map tiles + telemetry (`Open-Meteo` weather, AQI, humidity, wind, barometric pressure, magnetic field, compass azimuth, altitude, sound level).

### Gallery & Reports
- **Smart Gallery & Batch Stamping:** Unified **Sort & Filter** menu (Newest/Oldest/Largest/Smallest/Name, Date/Month/Year grouping, Photos/Videos, GPS Tagged/No GPS, Portrait/Landscape, Year, Folder), day-select circles, Scoped Storage-safe Delete with confirmation dialogs, and multi-photo **Add GPS Stamp** with custom Date/Time & scale controls.
- **Exportable Field Reports:** Branded **PDF Photo Reports**, side-by-side **Before / After PDFs**, **Word (.doc)**, **Excel / CSV**, **Google Earth KML / KMZ**, and encrypted `.gmc` location/note backups.

### In-App Over-the-Air (OTA) Updates
- Automatically checks [`version.json`](https://github.com/Badri9th/GpsMapCamera/releases/latest/download/version.json) from **GitHub Releases** when the camera opens (toggleable in **Settings → App Updates & Version**).
- Shows an in-app update dialog with release notes, live APK download progress bar, and launches the Android package installer directly.
- Persistent release signing lets new versions upgrade cleanly **without uninstalling** the existing signed release app.

---

## Tech Stack
- **Language / UI:** Kotlin `2.3.20`, Jetpack Compose (`Material 3`), Navigation Compose
- **Camera / Media:** AndroidX CameraX `1.4.2` (`core`, `camera2`, `lifecycle`, `video`, `view`, `effects`), ExifInterface `1.4.0`, Coil `2.7.0`
- **Maps & Location:** Google Play Services Location `21.3.0`, OSMDroid `6.1.20`
- **Utilities:** ZXing `3.5.3`, Kotlinx Serialization JSON `1.8.0`, Coroutines `1.10.2`

---

## Build & Release Signing Setup

### Local Build
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed release APK (requires keystore.properties locally)
./gradlew assembleRelease
```

### Keystore & GitHub Actions Secrets
To publish signed release APKs via [.github/workflows/release.yml](.github/workflows/release.yml) so users can update in-place without uninstalling:

1. Generate a persistent release keystore locally (keep `keystore/` and `keystore.properties` out of Git — both are in `.gitignore`):
   ```bash
   keytool -genkeypair -v -keystore keystore/gpsmapcamera-release.jks -storetype PKCS12 \
     -alias gpsmapcamera -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Add these 4 **GitHub Repository Secrets** under **Settings → Secrets and variables → Actions**:
   - `RELEASE_KEYSTORE_BASE64`: Base64-encoded contents of `gpsmapcamera-release.jks`
   - `KEYSTORE_PASSWORD`: Keystore password
   - `KEY_ALIAS`: Key alias (`gpsmapcamera`)
   - `KEY_PASSWORD`: Key password
3. Push a tag like `v1.0.0` (or trigger **Build & Publish Android Release** manually in the **Actions** tab) to build, test, generate `version.json`, and publish the signed APK to **GitHub Releases**.
