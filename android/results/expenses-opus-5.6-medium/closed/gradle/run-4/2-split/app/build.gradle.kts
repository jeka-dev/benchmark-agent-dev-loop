plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // AGP compiles the Kotlin of the applications itself, with the version given here.
    alias(libs.plugins.kotlin.jvm) apply false
}
