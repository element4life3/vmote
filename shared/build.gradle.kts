// The code VMote shares between its Android app and the iPhone app: the projector protocol,
// status decoding, scenes and the rest of the logic, plus VMote's look: theme, keys, D-pad, rocker,
// panels and banner (ui/components, ui/theme), the screens and ConnectionViewModel. Each phone
// supplies its own sockets and settings storage (ProjectorPlatform) and its own camera, permissions
// and the like for the screens (PlatformUi); Android's are in app/.
//
// Compose Multiplatform 1.11.1 and its Material3 1.9.0 are on Android exactly the androidx
// Compose 1.11 and Material3 1.4.0 the app already uses, so sharing changes nothing on Android.
// Check that mapping before upgrading: the app's androidx Compose, Material3 and lifecycle versions
// have to move with it (app/build.gradle.kts).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    android {
        namespace = "com.mkonieczki.valerionremote.shared"
        compileSdk = 37
        minSdk = 26
        withHostTest {}
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.compose.runtime:runtime:1.11.1")
            api("org.jetbrains.compose.foundation:foundation:1.11.1")
            api("org.jetbrains.compose.ui:ui:1.11.1")
            api("org.jetbrains.compose.material3:material3:1.9.0")
            // The tab bar / rail (MainTabsScaffold): androidx navigation-suite 1.4.0 on Android, as before.
            api("org.jetbrains.compose.material3:material3-adaptive-navigation-suite:1.9.0")
            api("org.jetbrains.compose.material3.adaptive:adaptive:1.1.2")
            // LifecycleResumeEffect (PollWhileVisible).
            api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.9.6")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            // ConnectionViewModel and the saved settings; the versions the app already uses.
            api("androidx.lifecycle:lifecycle-viewmodel:2.10.0")
            api("androidx.datastore:datastore-preferences-core:1.2.1")
            // IOException in common code (on Android it is java.io.IOException).
            api("org.jetbrains.kotlinx:kotlinx-io-core:0.9.1")
            // A lock for ReplyRouter, which socket threads and the UI both call.
            implementation("org.jetbrains.kotlinx:atomicfu:0.33.0")
        }
        iosMain.dependencies {
            // Decodes the app and What's new icons (IosIcons.kt), Android's own vector files.
            implementation("org.jetbrains.compose.components:components-resources:1.11.1")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
