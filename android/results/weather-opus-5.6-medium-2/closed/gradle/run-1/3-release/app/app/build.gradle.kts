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

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.jks")
            keyAlias = "weather"
            // Without the variable, only the release builds fail.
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

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
    testImplementation(libs.mockwebserver)
}

// dist copies the debug APKs, and distRelease the release ones, to dist/<edition>-<build type>.apk.
for ((taskName, buildType) in listOf("dist" to "debug", "distRelease" to "release")) {
    tasks.register<Copy>(taskName) {
        group = "build"
        description = "Builds the $buildType APK of each edition into dist."
        dependsOn("assemble${buildType.replaceFirstChar { it.uppercase() }}")
        for (edition in listOf("free", "paid")) {
            from(layout.buildDirectory.file("outputs/apk/$edition/$buildType/app-$edition-$buildType.apk"))
        }
        into(rootProject.layout.projectDirectory.dir("dist"))
        rename { it.removePrefix("app-") }
    }
}

// The Android plugin would otherwise blame the keystore file when the password is missing.
tasks.matching { it.name.startsWith("validateSigning") && it.name.endsWith("Release") }.configureEach {
    val hasPassword = providers.environmentVariable("WEATHER_PASSWORD").map { it.isNotEmpty() }.orElse(false)
    doFirst {
        if (!hasPassword.get()) {
            throw GradleException("Set the environment variable WEATHER_PASSWORD to sign the release.")
        }
    }
}
