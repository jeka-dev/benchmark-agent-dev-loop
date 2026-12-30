buildscript {
    dependencies {
        // Replaces the older Kotlin that the Android Gradle plugin comes with.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
