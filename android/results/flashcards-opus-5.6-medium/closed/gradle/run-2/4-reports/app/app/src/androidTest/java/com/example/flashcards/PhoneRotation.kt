package com.example.flashcards

import android.app.UiAutomation
import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource

/** Turns the phone during a test, and puts it upright again after it. */
class PhoneRotation : ExternalResource() {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** Returns once the activity is displayed in landscape. */
    fun turnToLandscape() {
        assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90))
        val deadline = System.currentTimeMillis() + 10_000
        while (!isLandscape()) {
            check(System.currentTimeMillis() < deadline) { "The activity did not turn" }
            Thread.sleep(50)
        }
    }

    override fun after() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    private fun isLandscape(): Boolean {
        var landscape = false
        instrumentation.runOnMainSync {
            landscape = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .any { it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        }
        return landscape
    }
}
