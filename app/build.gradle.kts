plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ledgur.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ledgur.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Personal app: sign release builds with the debug key so "Build APK" works without a keystore.
            signingConfig = signingConfigs.getByName("debug")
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
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.animation:animation")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Barcode / QR rendering for loyalty & ID cards in the wallet
    implementation("com.google.zxing:core:3.5.3")
}

// After every APK build, put a copy in the LedgUR folder itself:
//   Build > Build APK(s) / Run        -> LedgUR-<version>-debug.apk
//   Build > Generate Signed APK / assembleRelease -> LedgUR-<version>.apk
afterEvaluate {
    val appVersion = android.defaultConfig.versionName ?: "dev"
    listOf("Debug", "Release").forEach { variant ->
        tasks.named("assemble$variant") {
            doLast {
                val outDir = project.layout.buildDirectory.dir("outputs/apk/${variant.lowercase()}").get().asFile
                val suffix = if (variant == "Debug") "-debug" else ""
                outDir.listFiles { f -> f.extension == "apk" }?.forEach { apk ->
                    val target = project.rootProject.file("LedgUR-$appVersion$suffix.apk")
                    apk.copyTo(target, overwrite = true)
                    println("LedgUR APK copied to ${target.absolutePath}")
                }
            }
        }
    }
}
