// The code VMote shares between its Android app and the iPhone app: the projector protocol,
// status decoding, scenes and the rest of the logic, plus VMote's look: theme, keys, D-pad, rocker,
// panels and banner (ui/components, ui/theme). Each phone has its own socket code (Android:
// app/.../net/ProjectorConnection.kt) and its own screens for now.
//
// Compose Multiplatform 1.11.1 and its Material3 1.9.0 are on Android exactly the androidx
// Compose 1.11 and Material3 1.4.0 the app already uses, so sharing changes nothing on Android.
// Check that mapping before upgrading: a newer Material3 needs compileSdk 37.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    android {
        namespace = "com.mkonieczki.valerionremote.shared"
        compileSdk = 36
        minSdk = 26
        withHostTest {}
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.compose.runtime:runtime:1.11.1")
            api("org.jetbrains.compose.foundation:foundation:1.11.1")
            api("org.jetbrains.compose.ui:ui:1.11.1")
            api("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            // ConnectionViewModel and the saved settings; the versions the app already uses.
            api("androidx.lifecycle:lifecycle-viewmodel:2.10.0")
            api("androidx.datastore:datastore-preferences-core:1.2.1")
            // IOException in common code (on Android it is java.io.IOException).
            api("org.jetbrains.kotlinx:kotlinx-io-core:0.9.1")
            // A lock for ReplyRouter, which socket threads and the UI both call.
            implementation("org.jetbrains.kotlinx:atomicfu:0.33.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
