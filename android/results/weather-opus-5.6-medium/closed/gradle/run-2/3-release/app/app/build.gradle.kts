plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example.weather"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.weather"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.jks")
            keyAlias = "weather"
            // Without this variable only the release builds fail: debug builds and tests don't need it.
            val password = providers.environmentVariable("WEATHER_PASSWORD").orNull
            storePassword = password
            keyPassword = password
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // The libraries bring the rules they need; the application needs none of its own.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            applicationIdSuffix = ".free"
        }
        create("paid") {
            dimension = "edition"
            applicationIdSuffix = ".paid"
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}

tasks.register<Copy>("distDebug") {
    group = "distribution"
    description = "Builds the debug APKs and copies them to dist/free-debug.apk and dist/paid-debug.apk."
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/apk/free/debug/app-free-debug.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/debug/app-paid-debug.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}

tasks.register<Copy>("distRelease") {
    group = "distribution"
    description = "Builds the signed release APKs and copies them to dist/free-release.apk and dist/paid-release.apk."
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/apk/free/release/app-free-release.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/release/app-paid-release.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}

// The message of the Android plugin for a missing password talks about the keystore file.
tasks.matching { it.name.startsWith("validateSigning") && it.name.endsWith("Release") }.configureEach {
    val hasPassword = providers.environmentVariable("WEATHER_PASSWORD").isPresent
    doFirst {
        if (!hasPassword) throw GradleException("Set the environment variable WEATHER_PASSWORD to sign the release.")
    }
}
