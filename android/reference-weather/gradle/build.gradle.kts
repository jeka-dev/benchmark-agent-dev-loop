buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") }
}
plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
}
android {
    namespace = "com.example.weather"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.weather"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }
    buildFeatures { buildConfig = true }
    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            applicationIdSuffix = ".free"
            buildConfigField("int", "MAX_CITIES", "3")
        }
        create("paid") {
            applicationIdSuffix = ".paid"
            buildConfigField("int", "MAX_CITIES", "Integer.MAX_VALUE")
        }
    }
    signingConfigs {
        create("release") {
            storeFile = file("release.jks")
            keyAlias = "weather"
            storePassword = System.getenv("WEATHER_PASSWORD")
            keyPassword = System.getenv("WEATHER_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs["release"]
        }
    }
}
dependencies {
    implementation("com.squareup.okhttp3:okhttp:5.3.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
