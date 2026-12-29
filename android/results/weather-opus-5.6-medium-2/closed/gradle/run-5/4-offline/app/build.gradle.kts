buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself; this sets the version of the compiler,
        // which has to be the one of the serialization plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
