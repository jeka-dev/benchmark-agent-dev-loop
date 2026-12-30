plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}

// Builds the debug APK of both applications and copies them to dist.
tasks.register<Copy>("dist") {
    group = "build"
    description = "Copies the debug APKs to dist/expenses-debug.apk and dist/split-debug.apk."
    dependsOn(":app:assembleDebug", ":split:assembleDebug")
    from("app/build/outputs/apk/debug/app-debug.apk") {
        rename { "expenses-debug.apk" }
    }
    from("split/build/outputs/apk/debug/split-debug.apk")
    into("dist")
}
