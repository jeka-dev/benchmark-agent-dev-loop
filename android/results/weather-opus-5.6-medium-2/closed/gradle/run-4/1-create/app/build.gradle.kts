buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself; this sets the compiler version it uses,
        // which has to match the one of the serialization plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
