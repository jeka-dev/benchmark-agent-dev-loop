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
        versionCode = 1
        versionName = "1.0"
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

// Copies the debug APKs to dist/free-debug.apk and dist/paid-debug.apk.
tasks.register<Copy>("dist") {
    group = "build"
    description = "Builds the debug APK of each edition into dist."
    dependsOn("assembleDebug")
    for (edition in listOf("free", "paid")) {
        from(layout.buildDirectory.file("outputs/apk/$edition/debug/app-$edition-debug.apk"))
    }
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { it.removePrefix("app-") }
}
