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
        versionCode = 1
        versionName = "1.0"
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

// Builds the debug APK of each edition, and puts them in dist/free-debug.apk and dist/paid-debug.apk.
tasks.register<Copy>("distDebug") {
    group = "distribution"
    description = "Puts the debug APKs in dist/free-debug.apk and dist/paid-debug.apk."
    into(rootProject.layout.projectDirectory.dir("dist"))
    for (edition in listOf("free", "paid")) {
        from(layout.buildDirectory.file("outputs/apk/$edition/debug/app-$edition-debug.apk"))
    }
    rename("app-(.*)", "$1")
    dependsOn("assembleFreeDebug", "assemblePaidDebug")
}
