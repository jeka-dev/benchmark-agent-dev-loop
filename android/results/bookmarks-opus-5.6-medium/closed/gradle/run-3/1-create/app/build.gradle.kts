buildscript {
    dependencies {
        // The Kotlin support built in the Android plugin uses the version found here.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
