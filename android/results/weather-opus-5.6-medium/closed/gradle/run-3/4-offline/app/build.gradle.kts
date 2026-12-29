buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself: this sets the version of the compiler it uses.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
