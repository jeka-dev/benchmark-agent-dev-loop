plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied anywhere: it sets the version of the Kotlin support built in the Android plugin.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
