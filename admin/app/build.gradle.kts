plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Build untuk Google Play (PWB_PLAY=1, dipakai saat membuat .aab): tanpa izin memasang aplikasi
// dan tanpa update sendiri dari website, karena Google Play melarang aplikasi memperbarui dirinya
// di luar Play Store. APK dari website tetap bisa update sendiri seperti biasa.
val untukPlay = System.getenv("PWB_PLAY") == "1"

android {
    namespace = "com.pwb.admin"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.pwb.admin"
        minSdk = 23
        targetSdk = 36          // biarkan angka bawaan project
        // Build otomatis GitHub memberi nomor versi sendiri (PWB_VERSION_CODE / PWB_VERSION_NAME)
        versionCode = System.getenv("PWB_VERSION_CODE")?.toIntOrNull() ?: 4
        versionName = System.getenv("PWB_VERSION_NAME") ?: "4.0.0"

        buildConfigField("boolean", "UPDATE_SENDIRI", (!untukPlay).toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Tanda tangan APK rilis di GitHub Actions (keystore & password dari GitHub Secrets).
    // Di Android Studio tetap pakai "Generate Signed App Bundle / APK" seperti biasa.
    val ciKeystore = System.getenv("PWB_KEYSTORE_FILE")
    signingConfigs {
        if (ciKeystore != null) {
            create("pwbCi") {
                storeFile = file(ciKeystore)
                storePassword = System.getenv("PWB_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PWB_KEY_ALIAS") ?: "pwb"
                keyPassword = System.getenv("PWB_KEY_PASSWORD")
            }
        }
    }

    // Versi Play: hapus izin REQUEST_INSTALL_PACKAGES lewat manifest tambahan
    if (untukPlay) {
        sourceSets.getByName("release").manifest.srcFile("src/play/AndroidManifest.xml")
    }

    buildTypes {
        release {
            if (ciKeystore != null) signingConfig = signingConfigs.getByName("pwbCi")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    // WebSocket ke server realtime PWB (peta armada langsung bergerak)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}