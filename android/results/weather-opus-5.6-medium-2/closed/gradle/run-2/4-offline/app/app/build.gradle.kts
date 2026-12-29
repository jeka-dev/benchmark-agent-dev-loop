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
        versionCode = 3
        versionName = "1.1.1"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.jks")
            keyAlias = "weather"
            // Only a release needs it: without it, the debug builds and the tests still run.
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
            signingConfig = signingConfigs["release"]
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            applicationIdSuffix = ".free"
            buildConfigField("int", "CITY_LIMIT", "3")
        }
        create("paid") {
            dimension = "edition"
            applicationIdSuffix = ".paid"
            buildConfigField("int", "CITY_LIMIT", "Integer.MAX_VALUE")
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

// Every build refreshes its APK in dist: free-debug.apk, paid-release.apk...
for (edition in listOf("free", "paid")) {
    for (type in listOf("debug", "release")) {
        val variant = edition.replaceFirstChar(Char::uppercase) + type.replaceFirstChar(Char::uppercase)
        val dist = tasks.register<Copy>("dist$variant") {
            dependsOn("package$variant")
            from(layout.buildDirectory.file("outputs/apk/$edition/$type/app-$edition-$type.apk"))
            into(rootProject.layout.projectDirectory.dir("dist"))
            rename { "$edition-$type.apk" }
        }
        tasks.matching { it.name == "assemble$variant" }.configureEach { finalizedBy(dist) }
    }
}

// Without the password, the error of the Android plugin is about the keystore file.
tasks.matching { it.name.matches(Regex("validateSigning.*Release")) }.configureEach {
    val hasPassword = providers.environmentVariable("WEATHER_PASSWORD").isPresent
    doFirst {
        if (!hasPassword) throw GradleException("Set WEATHER_PASSWORD, the password of release.jks, to build a release.")
    }
}
