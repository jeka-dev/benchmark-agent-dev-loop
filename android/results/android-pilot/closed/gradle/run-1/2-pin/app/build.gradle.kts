plugins {
    alias(libs.plugins.android.application) apply false
    // Kotlin is built into the Android plugin; this sets the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
