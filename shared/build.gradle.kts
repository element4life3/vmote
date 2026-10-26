// The code VMote shares between its Android app and the iPhone app: the projector protocol,
// status decoding, scenes and the other logic that isn't about sockets or screens.
// Each phone has its own socket code (Android: app/.../net/ProjectorConnection.kt).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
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
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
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
