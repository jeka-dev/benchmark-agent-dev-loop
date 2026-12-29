import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}

abstract class DeviceLock : BuildService<BuildServiceParameters.None>

val deviceLock = gradle.sharedServices.registerIfAbsent("deviceLock", DeviceLock::class) {
    maxParallelUsages = 1
}

// What the applications have in common.
subprojects {
    pluginManager.withPlugin("com.android.application") {
        configure<ApplicationExtension> {
            compileSdk = 36
            buildToolsVersion = "36.0.0"
            defaultConfig {
                minSdk = 26
                targetSdk = 36
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            buildFeatures {
                compose = true
            }
            // Lists the translations, for the language setting of each application in Android 13.
            androidResources {
                generateLocaleConfig = true
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
        }

        // Every debug build also delivers dist/<name>-debug.apk.
        val apk = layout.buildDirectory.file("outputs/apk/debug/${project.name}-debug.apk")
        val delivered = provider {
            val name = extensions.getByType<ApplicationExtension>().namespace!!.substringAfterLast('.')
            rootProject.layout.projectDirectory.file("dist/$name-debug.apk")
        }
        val distDebug = tasks.register("distDebug") {
            inputs.file(apk)
            outputs.file(delivered)
            mustRunAfter(tasks.matching { it.name == "assembleDebug" })
            doLast { inputs.files.singleFile.copyTo(outputs.files.singleFile, overwrite = true) }
        }
        tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(distDebug) }

        // The screen tests of two applications cannot share the screen of a device.
        tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach { usesService(deviceLock) }
    }
}
