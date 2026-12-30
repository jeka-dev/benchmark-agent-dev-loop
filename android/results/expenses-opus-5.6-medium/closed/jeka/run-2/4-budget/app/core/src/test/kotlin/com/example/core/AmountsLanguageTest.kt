package com.example.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

@RunWith(AndroidJUnit4::class)
class AmountsLanguageTest {

    @Test
    fun `shows a comma in French, and a point in any other language`() {
        mapOf(
            "fr-rFR" to "12,50 €", "fr-rCA" to "12,50 €",
            "en-rUS" to "12.50 €", "de-rDE" to "12.50 €", "ar-rEG" to "12.50 €",
        ).forEach { (language, expected) ->
            RuntimeEnvironment.setQualifiers(language)
            val resources = ApplicationProvider.getApplicationContext<Context>().resources
            assertEquals(language, expected, resources.formatAmount(BigDecimal("12.5")))
        }
    }
}
