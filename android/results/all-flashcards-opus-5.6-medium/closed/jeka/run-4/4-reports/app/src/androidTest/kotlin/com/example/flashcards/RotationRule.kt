package com.example.flashcards

import android.app.Activity
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.ParcelFileDescriptor
import android.view.Display
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Turns the device for real, and gives its rotation setting back at the end of the test. */
class RotationRule : ExternalResource() {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var initialSetting: String

    override fun before() {
        initialSetting = shell("cmd window user-rotation").trim()
    }

    override fun after() {
        // Otherwise the rotation of this test can still apply to the next one.
        shell("cmd window user-rotation lock 0")
        shell("cmd window user-rotation $initialSetting")
    }

    /**
     * Turns the device by a quarter, and returns once Android has created the activity again. Checking it matters:
     * if the device didn't turn, the test would pass without testing anything.
     */
    fun <A : Activity> turnDevice(scenario: ActivityScenario<A>, compose: ComposeTestRule) {
        val before = scenario.current()
        val orientationBefore = before.resources.configuration.orientation
        val display = instrumentation.targetContext.getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
        shell("cmd window user-rotation lock ${(display.rotation + 1) % 4}")
        compose.waitUntil("the activity is created again in the other orientation", 10_000) {
            val current = scenario.current()
            val orientation = current.resources.configuration.orientation
            current !== before && orientation != orientationBefore && orientation != Configuration.ORIENTATION_UNDEFINED
        }
    }

    private fun <A : Activity> ActivityScenario<A>.current(): A {
        lateinit var current: A
        onActivity { current = it }
        return current
    }

    /** Reads the output to its end, so that the command is finished on return. */
    private fun shell(command: String): String {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }
}
