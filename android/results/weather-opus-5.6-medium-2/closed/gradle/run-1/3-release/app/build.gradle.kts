plugins {
    alias(libs.plugins.android.application) apply false
    // Never applied: Kotlin is built into the Android plugin. This sets the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
