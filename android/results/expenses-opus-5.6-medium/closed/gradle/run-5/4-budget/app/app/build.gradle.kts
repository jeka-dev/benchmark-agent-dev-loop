plugins {
    // The Android plugin compiles Kotlin by itself since its version 9.
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// The SDK versions and other common settings are in the root build file.
android {
    namespace = "com.example.expenses"

    defaultConfig {
        applicationId = "com.example.expenses"
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.androidx.uiautomator)
}
