plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied by the app: AGP compiles Kotlin itself. This only sets the Kotlin version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
