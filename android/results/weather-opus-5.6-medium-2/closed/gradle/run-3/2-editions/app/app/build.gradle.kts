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
        versionCode = 1
        versionName = "1.0"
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

// Copies the debug APK of each edition to dist/ each time it is assembled.
for ((edition, variant) in listOf("free" to "FreeDebug", "paid" to "PaidDebug")) {
    val distApk = tasks.register<Copy>("dist$variant") {
        mustRunAfter("assemble$variant")
        from(layout.buildDirectory.file("outputs/apk/$edition/debug/app-$edition-debug.apk"))
        into(rootProject.layout.projectDirectory.dir("dist"))
        rename { "$edition-debug.apk" }
    }
    tasks.matching { it.name == "assemble$variant" }.configureEach { finalizedBy(distApk) }
}
