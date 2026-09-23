plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mkonieczki.valerionremote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mkonieczki.valerionremote"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
