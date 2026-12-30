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

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            applicationId = "com.example.weather.free"
            buildConfigField("boolean", "PAID", "false")
        }
        create("paid") {
            applicationId = "com.example.weather.paid"
            buildConfigField("boolean", "PAID", "true")
        }
    }

    signingConfigs {
        create("release") {
            // Only the release build needs the password, which is in no file of the project.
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
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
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

// `assembleDebug` and `assembleRelease` also put the APKs in dist/<edition>-<build type>.apk.
for (edition in listOf("free", "paid")) {
    for (buildType in listOf("debug", "release")) {
        val variant = edition.replaceFirstChar(Char::uppercase) + buildType.replaceFirstChar(Char::uppercase)
        val distApk = tasks.register<Copy>("dist${variant}Apk") {
            dependsOn("package$variant")
            from(layout.buildDirectory.file("outputs/apk/$edition/$buildType/app-$edition-$buildType.apk"))
            into(rootProject.layout.projectDirectory.dir("dist"))
            rename { "$edition-$buildType.apk" }
        }
        tasks.matching { it.name == "assemble$variant" }.configureEach {
            finalizedBy(distApk)
        }
    }
}

val hasPassword = providers.environmentVariable("WEATHER_PASSWORD").isPresent
tasks.matching { it.name.matches(Regex("validateSigning.*Release")) }.configureEach {
    doFirst {
        if (!hasPassword) {
            throw GradleException("Set WEATHER_PASSWORD to the password of release.jks to sign the release.")
        }
    }
}
