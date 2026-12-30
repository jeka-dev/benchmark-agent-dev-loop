plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied: AGP compiles Kotlin itself, this only sets the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
