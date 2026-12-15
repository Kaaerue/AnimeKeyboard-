plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.said.animekeyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.said.animekeyboard"
        minSdk = 24
        targetSdk = 34
        versionCode = 6
        versionName = "1.3.2"
    }

    // Signing: pakai kunci sendiri dari environment (GitHub Secrets) kalau ada,
    // kalau tidak, pakai keystore bawaan repo (app/animekeyboard.keystore).
    val keystorePath = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (!keystorePath.isNullOrEmpty()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            } else {
                storeFile = file("animekeyboard.keystore")
                storePassword = "animekeyboard"
                keyAlias = "animekb"
                keyPassword = "animekeyboard"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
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
    implementation("androidx.core:core-ktx:1.13.1")
}
