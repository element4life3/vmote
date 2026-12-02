plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mkonieczki.valerionremote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mkonieczki.vmote"
        minSdk = 26
        targetSdk = 36
        versionCode = 20
        versionName = "1.18"
    }

    // The Play upload key lives outside the repo: its path and passwords come from
    // ~/.gradle/gradle.properties (VMOTE_UPLOAD_*). Without them, release builds are simply unsigned.
    val uploadStoreFile = providers.gradleProperty("VMOTE_UPLOAD_STORE_FILE").orNull
    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = file(uploadStoreFile)
                storePassword = providers.gradleProperty("VMOTE_UPLOAD_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("VMOTE_UPLOAD_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("VMOTE_UPLOAD_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            // Its own app ID so development installs sit beside the Play Store version
            // instead of clashing with it (different signing keys can't share one ID).
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (uploadStoreFile != null) signingConfig = signingConfigs.getByName("upload")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // The projector code shared with the iPhone app (shared/).
    implementation(project(":shared"))

    // NOTE: androidx.core:core-ktx 1.19.0+ and androidx.lifecycle 2.11.0+ set
    // minCompileSdk=37, which conflicts with this project's mandated compileSdk 36
    // (confirmed via AAR metadata build failures). Pinning to the last versions
    // compatible with compileSdk 36 instead; androidx.activity:activity-compose:1.13.0
    // itself depends on core-ktx 1.18.0, confirming it is a supported combination.
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    // LifecycleResumeEffect for PollWhileVisible. Already on the classpath transitively at this
    // exact version; declared so the code doesn't depend on another library's internals.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Valerion Remote extras (needed by later tasks in the plan)
    // NOTE: the plan's "verified" pin (1.5.0-alpha28) requires compileSdk 37 (confirmed via
    // its AAR metadata) and conflicts with this project's mandated compileSdk 36. Using the
    // stable 1.4.0 release instead, which strictly depends on material3-android:[1.4.0] --
    // exactly the material3 version already in use here. See task-1-report.md for details.
    implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.4.0")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // MAC scanning (docs/superpowers/specs/2026-09-28-mac-scan-design.md). CameraX 1.6.2: its AARs
    // declare minCompileSdk 36, matching this project (1.7 is alpha). ML Kit text recognition via
    // Google Play services (~0.1 MB; the model comes from Play services, requested at install by
    // the manifest's com.google.mlkit.vision.DEPENDENCIES) rather than the ~4.4 MB bundled one.
    implementation("androidx.camera:camera-camera2:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-compose:1.6.2")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
