plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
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

    signingConfigs {
        create("release") {
            val password = providers.environmentVariable("WEATHER_PASSWORD").orNull
            storeFile = rootProject.file("release.jks")
            storePassword = password
            keyAlias = "weather"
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
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.recyclerview)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}

// ./gradlew dist builds the debug APKs and puts them in dist/free-debug.apk and dist/paid-debug.apk.
tasks.register<Copy>("dist") {
    dependsOn("assembleFreeDebug", "assemblePaidDebug")
    from(layout.buildDirectory.file("outputs/apk/free/debug/app-free-debug.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/debug/app-paid-debug.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename("app-(.*)", "$1")
}

// WEATHER_PASSWORD=... ./gradlew distRelease does the same with the release APKs:
// dist/free-release.apk and dist/paid-release.apk.
tasks.register<Copy>("distRelease") {
    dependsOn("assembleFreeRelease", "assemblePaidRelease")
    from(layout.buildDirectory.file("outputs/apk/free/release/app-free-release.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/release/app-paid-release.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename("app-(.*)", "$1")
}

// Without this, the build says that the keystore is not set, whereas only its password is.
val weatherPassword = providers.environmentVariable("WEATHER_PASSWORD")
tasks.matching { it.name.matches(Regex("validateSigning.*Release")) }.configureEach {
    val password = weatherPassword
    doFirst {
        check(password.isPresent) { "Set WEATHER_PASSWORD to the password of release.jks to sign the release." }
    }
}
