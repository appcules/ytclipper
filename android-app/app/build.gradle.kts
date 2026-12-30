import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing: read from ../keystore.properties (written by CI from
// YTCLIPPER_ANDROID_* variables; never committed). Without it the release
// APK falls back to debug signing so local builds still work.
val keystoreProperties = Properties().apply {
    val propFile = rootProject.file("keystore.properties")
    if (propFile.exists()) {
        propFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.appcules.ytclipper"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.appcules.ytclipper"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.1.3"
        // arm64 only: Anand's phone + virtually all modern Androids.
        // Keeps the bundled Python/ffmpeg payload to one ABI.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            if (keystoreProperties.getProperty("storeFile") != null) {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystoreProperties.getProperty("storeFile") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        jniLibs {
            // youtubedl-android ships executables as .so files that must be
            // extracted to disk to run (see its README).
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // yt-dlp + Python + QuickJS (JS challenge solver) + ffmpeg for Android.
    // GPL-3.0 library: distributing this APK carries GPL source-offer
    // obligations for the combined work. See android-app/README.md.
    val youtubedlAndroid = "0.18.1"
    implementation("io.github.junkfood02.youtubedl-android:library:$youtubedlAndroid")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$youtubedlAndroid")
    implementation("androidx.core:core-ktx:1.15.0")
}
