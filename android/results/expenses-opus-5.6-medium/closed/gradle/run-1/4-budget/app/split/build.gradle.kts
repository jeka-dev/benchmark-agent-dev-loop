plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.split"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.split"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // Lists the languages of the application in the system settings, from Android 13.
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

// Puts the debug APK in dist/split-debug.apk each time it is assembled.
val distDebug = tasks.register<Copy>("distDebug") {
    from(layout.buildDirectory.file("outputs/apk/debug/split-debug.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(distDebug) }

// Both applications would otherwise be tested at the same time, and hide each other on the device.
tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    mustRunAfter(":app:connectedDebugAndroidTest")
}
