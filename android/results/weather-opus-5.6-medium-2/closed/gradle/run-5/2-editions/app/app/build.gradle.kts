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
        versionCode = 1
        versionName = "1.0"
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

// `assembleDebug` also puts the APKs in dist/free-debug.apk and dist/paid-debug.apk.
for (edition in listOf("free", "paid")) {
    val name = edition.replaceFirstChar(Char::uppercase)
    val distDebugApk = tasks.register<Copy>("dist${name}DebugApk") {
        dependsOn("package${name}Debug")
        from(layout.buildDirectory.file("outputs/apk/$edition/debug/app-$edition-debug.apk"))
        into(rootProject.layout.projectDirectory.dir("dist"))
        rename { "$edition-debug.apk" }
    }
    tasks.matching { it.name == "assemble${name}Debug" }.configureEach {
        finalizedBy(distDebugApk)
    }
}
