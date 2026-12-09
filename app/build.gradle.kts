import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.FileInputStream
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

// ---------------------------------------------------------------------------
// Signing strategy — NO signing key required.
//
// Precedence for release signing:
//   1. keystore.properties in rootDir  (written by CI if secrets exist)
//   2. Env vars KEYSTORE_PATH / STORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD
//   3. AGP's built-in debug keystore   (ALWAYS available, always works)
//
// Result: `assembleRelease` always produces a signed APK. If you later add
// real signing secrets, they automatically take over — no code change needed.
// ---------------------------------------------------------------------------
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
  if (keystorePropsFile.exists()) {
    FileInputStream(keystorePropsFile).use { load(it) }
  }
}

data class SigningSource(
  val path: String?,
  val storePassword: String?,
  val alias: String?,
  val keyPassword: String?,
) { val isUsable get() = path != null && file(path).exists() }

fun resolveSigning(): SigningSource =
  if (keystorePropsFile.exists()) {
    SigningSource(
      path          = keystoreProps.getProperty("storeFile"),
      storePassword = keystoreProps.getProperty("storePassword"),
      alias         = keystoreProps.getProperty("keyAlias"),
      keyPassword   = keystoreProps.getProperty("keyPassword"),
    )
  } else {
    val envPath = System.getenv("KEYSTORE_PATH")
    SigningSource(
      path          = envPath,
      storePassword = System.getenv("STORE_PASSWORD"),
      alias         = System.getenv("KEY_ALIAS"),
      keyPassword   = System.getenv("KEY_PASSWORD"),
    )
  }

val customSigning = resolveSigning()
val hasCustomSigning = customSigning.isUsable

android {
  namespace = "com.gitupload"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.gitupload.app"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    if (hasCustomSigning) {
      create("release") {
        storeFile     = file(customSigning.path!!)
        storePassword = customSigning.storePassword
        keyAlias      = customSigning.alias
        keyPassword   = customSigning.keyPassword
      }
    }
    // No "release" signingConfig is created when no key is available.
    // We fall back to the built-in "debug" one below.
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
      )
      // KEY LINE: use custom signing if available, otherwise AGP's debug
      // keystore. Either way the APK is signed → assembleRelease never fails.
      signingConfig = if (hasCustomSigning) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
    }
    debug { signingConfig = signingConfigs.getByName("debug") }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation("androidx.documentfile:documentfile:1.0.1")
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.retrofit)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)

  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)

  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)

  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
