buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself; this aligns its compiler with the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
