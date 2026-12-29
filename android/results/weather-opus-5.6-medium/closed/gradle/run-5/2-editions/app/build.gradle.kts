buildscript {
    dependencies {
        // Gives the Kotlin support built into the Android plugin the version of the serialization plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
