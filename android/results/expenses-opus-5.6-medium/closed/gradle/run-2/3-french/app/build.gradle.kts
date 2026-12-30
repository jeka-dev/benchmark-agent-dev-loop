plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied: AGP compiles Kotlin itself, this only sets the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

tasks.register<Copy>("distDebug") {
    group = "distribution"
    description = "Builds the debug APKs and copies them to dist."
    dependsOn(":app:assembleDebug", ":split:assembleDebug")
    from("app/build/outputs/apk/debug/app-debug.apk") { rename { "expenses-debug.apk" } }
    from("split/build/outputs/apk/debug/split-debug.apk")
    into("dist")
}
