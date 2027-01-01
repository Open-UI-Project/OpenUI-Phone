plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "org.openui.phone"
  compileSdk { version = release(37) }

  defaultConfig {
    applicationId = "org.openui.phone"
    minSdk = 24
    targetSdk = 36
    versionCode = 7
    versionName = "3.0.2"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    val customKeystorePath = System.getenv("KEYSTORE_PATH")
    val defaultReleaseFile = file("${rootDir}/release.keystore").takeIf { it.exists() }
      ?: file("${rootDir}/release.jks").takeIf { it.exists() }
      ?: file("${rootDir}/my-upload-key.jks").takeIf { it.exists() }
      ?: if (customKeystorePath != null) file(customKeystorePath).takeIf { it.exists() } else null

    if (defaultReleaseFile != null) {
      create("release") {
        storeFile = defaultReleaseFile
        storePassword = System.getenv("STORE_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD") ?: ""
        keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
        keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("STORE_PASSWORD") ?: ""
      }
    }

    val debugKeystoreFile = file("${rootDir}/debug.keystore").takeIf { it.exists() }
    if (debugKeystoreFile != null) {
      create("debugConfig") {
        storeFile = debugKeystoreFile
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

      val releaseConfig = signingConfigs.findByName("release")
      val debugConfig = signingConfigs.findByName("debugConfig")
      when {
        releaseConfig != null -> signingConfig = releaseConfig
        debugConfig != null -> signingConfig = debugConfig
        else -> {
          // Builds unsigned release APK if no keystore file is found
        }
      }
    }
    debug {
      signingConfigs.findByName("debugConfig")?.let {
        signingConfig = it
      }
    }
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
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.graphics.shapes)
  implementation(libs.haze)
  implementation(libs.haze.blur)
  implementation(libs.haze.blur.material3)
  implementation(libs.haze.glass)
  implementation(libs.haze.glass.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
