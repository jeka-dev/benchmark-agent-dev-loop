plugins {
    alias(libs.plugins.android.application) apply false
    // Never applied, since the Android plugin compiles Kotlin itself: this sets the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
