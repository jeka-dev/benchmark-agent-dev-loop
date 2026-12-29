plugins {
    alias(libs.plugins.android.application) apply false
    // AGP compiles Kotlin by itself; this only sets the version of the compiler it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
