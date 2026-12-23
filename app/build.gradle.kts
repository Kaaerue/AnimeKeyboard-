import java.net.URL
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Model wajah (deteksi BlazeFace MediaPipe + embedding Intel 0095, keduanya
// Apache-2.0; lihat NOTICE) tidak disimpan sebagai binary di repo. Saat
// build, berkasnya diunduh dari rilis models-v2 face_detection_tflite,
// diverifikasi SHA-256-nya, lalu dibundel sebagai asset APK. Runtime
// aplikasi tetap 100% offline (tanpa izin internet).
val faceModelsDir = layout.buildDirectory.dir("generated/faceModels/assets")
val faceModelFiles = mapOf(
    "face_detection_back.tflite" to
        "e376cf6b168d5ece8a3cedb94acc4eb168a136aede125ccc3d903ef38f5beda8",
    "intel0095_float32.tflite" to
        "0dd1addf3b165e61b1f1a1a957eeeaf1b9ce0c33472d48faa52b92a4fc9a83a0",
)
val downloadFaceModels by tasks.registering {
    description = "Unduh + verifikasi model wajah untuk dibundel ke APK"
    outputs.dir(faceModelsDir)
    inputs.property("files", faceModelFiles)
    doLast {
        val dir = faceModelsDir.get().asFile
        dir.mkdirs()
        for ((name, expectedSha) in faceModelFiles) {
            val target = dir.resolve(name)
            fun sha256(file: java.io.File): String {
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                return digest.digest().joinToString("") { "%02x".format(it) }
            }
            if (target.exists() && sha256(target) == expectedSha) continue
            val url = URL(
                "https://github.com/hugocornellier/face_detection_tflite/" +
                    "releases/download/models-v2/$name",
            )
            logger.lifecycle("Mengunduh model wajah $name ...")
            url.openStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            val actual = sha256(target)
            check(actual == expectedSha) {
                "SHA-256 $name tidak cocok: $actual != $expectedSha"
            }
        }
    }
}

android {
    namespace = "com.said.animekeyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.said.animekeyboard"
        minSdk = 24
        targetSdk = 34
        versionCode = 17
        versionName = "2.3.1"
        // Runtime LiteRT native hanya untuk ABI HP nyata; x86 emulator
        // tidak lagi didukung supaya APK tidak membengkak.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(faceModelsDir.get().asFile)
        }
    }

    androidResources {
        noCompress += "tflite"
    }

    // Signing: kunci hanya dari environment (GitHub Secrets).
    // Build lokal tanpa kunci memakai kunci debug.
    val keystorePath = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (!keystorePath.isNullOrEmpty()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystorePath.isNullOrEmpty()) "debug" else "release")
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

tasks.named("preBuild") {
    dependsOn(downloadFaceModels)
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // Runtime TensorFlow Lite untuk model deteksi + embedding wajah
    implementation("org.tensorflow:tensorflow-lite:2.16.1")
    testImplementation("junit:junit:4.13.2")
}
