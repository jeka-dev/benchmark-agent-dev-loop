plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example.weather"
    compileSdk = 36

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
            buildConfigField("com.example.weather.Edition", "EDITION", "com.example.weather.Edition.FREE")
        }
        create("paid") {
            dimension = "edition"
            applicationId = "com.example.weather.paid"
            buildConfigField("com.example.weather.Edition", "EDITION", "com.example.weather.Edition.PAID")
        }
    }

    signingConfigs {
        create("release") {
            // Without the variable, only the release packaging fails: the rest still builds.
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
            // The libraries bring the rules they need, and the application needs none of its own.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.recyclerview)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.material)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
}

// Says what is missing: the message of the Android plugin is about the keystore file.
val checkReleasePassword = tasks.register("checkReleasePassword") {
    val hasPassword = providers.environmentVariable("WEATHER_PASSWORD").map { it.isNotEmpty() }.orElse(false)
    doLast {
        if (!hasPassword.get()) throw GradleException("Set WEATHER_PASSWORD to sign the release.")
    }
}
tasks.matching { it.name.startsWith("validateSigning") && it.name.endsWith("Release") }.configureEach {
    dependsOn(checkReleasePassword)
}

// Builds the debug APK of each edition, and puts them in dist/free-debug.apk and dist/paid-debug.apk.
tasks.register<Copy>("distDebug") {
    group = "distribution"
    description = "Copies the debug APKs of both editions to dist."
    dependsOn("assembleFreeDebug", "assemblePaidDebug")
    from(layout.buildDirectory.file("outputs/apk/free/debug/app-free-debug.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/debug/app-paid-debug.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}

// Builds the release APK of each edition, and puts them in dist/free-release.apk and dist/paid-release.apk.
tasks.register<Copy>("distRelease") {
    group = "distribution"
    description = "Copies the release APKs of both editions to dist. Needs WEATHER_PASSWORD."
    dependsOn("assembleFreeRelease", "assemblePaidRelease")
    from(layout.buildDirectory.file("outputs/apk/free/release/app-free-release.apk"))
    from(layout.buildDirectory.file("outputs/apk/paid/release/app-paid-release.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}
