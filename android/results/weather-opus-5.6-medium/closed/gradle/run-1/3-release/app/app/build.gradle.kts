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
            // Never written in the project. Without it, only the release builds fail.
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

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            applicationIdSuffix = ".free"
            buildConfigField("Edition", "EDITION", "Edition.FREE")
        }
        create("paid") {
            dimension = "edition"
            applicationIdSuffix = ".paid"
            buildConfigField("Edition", "EDITION", "Edition.PAID")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}

// distDebug and distRelease build the APK of each edition, and put them in dist/<edition>-<build type>.apk.
for (type in listOf("debug", "release")) {
    val suffix = type.replaceFirstChar { it.uppercase() }
    tasks.register<Copy>("dist$suffix") {
        group = "distribution"
        description = "Puts the $type APKs in dist/free-$type.apk and dist/paid-$type.apk."
        into(rootProject.layout.projectDirectory.dir("dist"))
        for (edition in listOf("free", "paid")) {
            from(layout.buildDirectory.file("outputs/apk/$edition/$type/app-$edition-$type.apk"))
        }
        rename("app-(.*)", "$1")
        dependsOn("assembleFree$suffix", "assemblePaid$suffix")
    }
}
