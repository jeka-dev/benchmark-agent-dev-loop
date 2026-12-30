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
            buildConfigField("Edition", "EDITION", "Edition.FREE")
        }
        create("paid") {
            dimension = "edition"
            applicationId = "com.example.weather.paid"
            buildConfigField("Edition", "EDITION", "Edition.PAID")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.jks")
            keyAlias = "weather"
            // Without the variable, everything but the packaging of the release can be built.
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
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.recyclerview)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.serialization.json)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
}

// Copies the APK of each variant to dist/, as free-debug.apk, each time it is assembled.
for (edition in listOf("free", "paid")) {
    for (type in listOf("debug", "release")) {
        val variant = edition.replaceFirstChar(Char::uppercase) + type.replaceFirstChar(Char::uppercase)
        val distApk = tasks.register<Copy>("dist$variant") {
            mustRunAfter("assemble$variant")
            from(layout.buildDirectory.file("outputs/apk/$edition/$type/app-$edition-$type.apk"))
            into(rootProject.layout.projectDirectory.dir("dist"))
            rename { "$edition-$type.apk" }
        }
        tasks.matching { it.name == "assemble$variant" }.configureEach { finalizedBy(distApk) }
    }
}
