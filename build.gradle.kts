// Top-level build file where you can add configuration options common to all sub-projects/modules.
//
// AGP 9+ has built-in Kotlin support, so the app module no longer applies
// org.jetbrains.kotlin.android. The Compose compiler plugin is still applied
// separately since it ships alongside the Kotlin compiler.
plugins {
    id("com.android.application") version "9.4.0" apply false
    id("com.android.kotlin.multiplatform.library") version "9.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}

// Pin the Kotlin Gradle Plugin version used by AGP's built-in Kotlin support
// to 2.4.20 (AGP 9.4.0's default minimum is lower than this).
buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}
