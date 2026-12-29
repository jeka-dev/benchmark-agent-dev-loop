import com.android.build.api.artifact.SingleArtifact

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
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            // Without the variable, only the release builds fail.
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

    // CITY_LIMIT is the number of cities the edition shows, null for all of them.
    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            applicationId = "com.example.weather.free"
            buildConfigField("Integer", "CITY_LIMIT", "3")
        }
        create("paid") {
            dimension = "edition"
            applicationId = "com.example.weather.paid"
            buildConfigField("Integer", "CITY_LIMIT", "null")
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

// Assembling a variant also puts its APK in dist, as dist/free-debug.apk or dist/paid-release.apk.
androidComponents {
    onVariants { variant ->
        val apkName = "${variant.flavorName}-${variant.buildType}.apk"
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val dist = tasks.register<Copy>("dist$variantName") {
            from(variant.artifacts.get(SingleArtifact.APK)) {
                include("*.apk")
                rename { apkName }
            }
            into(rootProject.layout.projectDirectory.dir("dist"))
        }
        tasks.matching { it.name == "assemble$variantName" }.configureEach { finalizedBy(dist) }
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.recyclerview)
    implementation(libs.coroutines.android)
    implementation(libs.material)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.serialization.json)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
