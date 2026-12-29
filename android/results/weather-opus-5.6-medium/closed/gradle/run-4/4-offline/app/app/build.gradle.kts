plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example.weather"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.1.1"
    }

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            applicationId = "com.example.weather.free"
            buildConfigField("boolean", "ALL_CITIES", "false")
        }
        create("paid") {
            dimension = "edition"
            applicationId = "com.example.weather.paid"
            buildConfigField("boolean", "ALL_CITIES", "true")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.jks")
            keyAlias = "weather"
            // Without it, only the release builds fail.
            val password = providers.environmentVariable("WEATHER_PASSWORD").orNull
            storePassword = password
            keyPassword = password
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }
}

dependencies {
    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.coroutines.android)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.material)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.recyclerview)
    implementation(libs.serialization.json)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}

tasks.register<Copy>("distDebug") {
    description = "Builds the debug APKs and copies them to dist/free-debug.apk and dist/paid-debug.apk."
    group = "distribution"
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/apk/free/debug/app-free-debug.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/debug/app-paid-debug.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}

tasks.register<Copy>("distRelease") {
    description = "Builds the release APKs and copies them to dist/free-release.apk and dist/paid-release.apk."
    group = "distribution"
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/apk/free/release/app-free-release.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/release/app-paid-release.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}
