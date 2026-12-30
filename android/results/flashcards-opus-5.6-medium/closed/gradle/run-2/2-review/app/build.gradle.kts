buildscript {
    dependencies {
        // AGP compiles Kotlin itself; this raises the compiler to the version of the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
