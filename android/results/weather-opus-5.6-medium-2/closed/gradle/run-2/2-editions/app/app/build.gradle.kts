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

// Every debug build refreshes the APK of its edition: dist/free-debug.apk, dist/paid-debug.apk.
for (edition in listOf("free", "paid")) {
    val variant = "${edition.replaceFirstChar(Char::uppercase)}Debug"
    val dist = tasks.register<Copy>("dist$variant") {
        dependsOn("package$variant")
        from(layout.buildDirectory.file("outputs/apk/$edition/debug/app-$edition-debug.apk"))
        into(rootProject.layout.projectDirectory.dir("dist"))
        rename { "$edition-debug.apk" }
    }
    tasks.matching { it.name == "assemble$variant" }.configureEach { finalizedBy(dist) }
}
