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
