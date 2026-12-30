buildscript {
    dependencies {
        // The Android plugin compiles Kotlin by itself: this only sets the version it uses.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
