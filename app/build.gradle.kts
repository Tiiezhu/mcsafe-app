import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

android {
    namespace = "com.museai.safecontainer"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.museai.safecontainer"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.1.0-safe"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Debug build: no minification, so the APK can be compared
            // class-for-class against the source. Never distribute a
            // debug-signed build as a release.
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // BuildConfig (VERSION_NAME/VERSION_CODE untuk tab Monitor)
        // tidak lagi dibuat otomatis sejak AGP 8 — harus diaktifkan.
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
    // Kunci aplikasi (sidik jari / PIN perangkat). Tidak ada data
    // biometrik yang dibaca aplikasi — verifikasi dilakukan sistem.
    implementation("androidx.biometric:biometric:1.1.0")
    // Fragment >= 1.3.0 wajib sejak MainActivity jadi FragmentActivity
    // (kunci aplikasi): lintVitalRelease gagal dengan
    // InvalidFragmentVersionForActivityResult bila versi Fragment
    // yang ter-resolve di bawah 1.3.0. Dipin eksplisit ke 1.8.7.
    implementation("androidx.fragment:fragment-ktx:1.8.7")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Deliberately NO other dependencies: no OkHttp/Retrofit, no
    // Firebase, no analytics/ads/crash-reporting, no Play Services.
}
