import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val keystoreProps = Properties()
val keystorePropsFile = rootProject.file("keystore.properties")
if (keystorePropsFile.exists()) {
  keystorePropsFile.inputStream().use { keystoreProps.load(it) }
}

val appVersionCode = project.findProperty("versionCode")?.toString()?.toIntOrNull() ?: 1
val appVersionName = project.findProperty("versionName")?.toString()?.takeIf { it.isNotBlank() } ?: "1.0.0"

android {
  namespace = "com.fieldcam.gpsmapcamera"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.fieldcam.gpsmapcamera"
    minSdk = 29
    targetSdk = 35
    versionCode = appVersionCode
    versionName = appVersionName
  }

  signingConfigs {
    val storePath = keystoreProps.getProperty("storeFile") ?: System.getenv("KEYSTORE_FILE")
    val storePwd = keystoreProps.getProperty("storePassword") ?: System.getenv("KEYSTORE_PASSWORD")
    val alias = keystoreProps.getProperty("keyAlias") ?: System.getenv("KEY_ALIAS")
    val keyPwd = keystoreProps.getProperty("keyPassword") ?: System.getenv("KEY_PASSWORD")
    val storeFileObj = storePath?.let { rootProject.file(it) }
    if (storeFileObj != null && storeFileObj.exists() && !storePwd.isNullOrBlank() && !alias.isNullOrBlank() && !keyPwd.isNullOrBlank()) {
      create("release") {
        storeFile = storeFileObj
        storePassword = storePwd
        keyAlias = alias
        keyPassword = keyPwd
      }
    }
  }

  buildTypes {
    release {
      signingConfig = signingConfigs.findByName("release")
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.navigation.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.video)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.camera.effects)

  implementation(libs.androidx.exifinterface)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.effect)
  implementation(libs.androidx.media3.transformer)
  implementation(libs.play.services.location)
  implementation(libs.osmdroid.android)
  implementation(libs.zxing.core)
  implementation(libs.coil.compose)

  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)

  testImplementation(libs.junit)
}
