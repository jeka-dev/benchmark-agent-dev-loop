package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {

    @Test
    fun `accepts a positive number with at most two decimals`() {
        val accepted = mapOf(
            "12" to "12.00",
            "12.5" to "12.50",
            "12.50" to "12.50",
            "0.01" to "0.01",
            "007" to "7.00",
            "123456789012345678901234567890.12" to "123456789012345678901234567890.12",
        )
        for ((text, expected) in accepted) {
            assertEquals(text, BigDecimal(expected), parseAmount(text))
        }
    }

    @Test
    fun `refuses any other amount`() {
        val refused = listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.", ".5", ".", "12.505", "12.500",
            "12,5", "1.2.3", "1e3", "0x10", "12 €", "1 000", " 12", "12\n", "NaN", "١٢",
        )
        for (text in refused) {
            assertNull("<$text>", parseAmount(text))
        }
    }

    @Test
    fun `formats with two decimals in every locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(parseAmount("12.5")!!))
                assertEquals("1234567.00 €", formatAmount(parseAmount("1234567")!!))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
