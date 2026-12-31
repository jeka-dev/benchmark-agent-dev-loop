package com.example.flashcards

import android.app.UiAutomation
import android.content.res.Configuration
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Turns the device, as the user does, and puts it back upright after the test. */
class PhoneRotation : ExternalResource() {

    private val uiAutomation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation

    fun turnToLandscape(scenario: ActivityScenario<MainActivity>) =
        turn(scenario, UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    fun turnToPortrait(scenario: ActivityScenario<MainActivity>) =
        turn(scenario, UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    override fun after() {
        uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    private fun turn(scenario: ActivityScenario<MainActivity>, rotation: Int, expectedOrientation: Int) {
        uiAutomation.setRotation(rotation)
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (orientation(scenario) != expectedOrientation) {
            check(SystemClock.uptimeMillis() < deadline) { "The screen did not turn" }
            SystemClock.sleep(50)
        }
    }

    private fun orientation(scenario: ActivityScenario<MainActivity>): Int {
        var orientation = Configuration.ORIENTATION_UNDEFINED
        scenario.onActivity { orientation = it.resources.configuration.orientation }
        return orientation
    }
}
