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
            "12,5" to "12.50",
            "12,50" to "12.50",
            "0,01" to "0.01",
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
            "12,", ",5", "12,505", "1,2,3", "1,234.50", "1.234,50", "1.2.3", "1e3", "0x10", "12 €", "1 000", " 12", "12\n", "NaN", "١٢",
        )
        for (text in refused) {
            assertNull("<$text>", parseAmount(text))
        }
    }

    @Test
    fun `formats with a comma in French`() {
        for (tag in listOf("fr", "fr-FR", "fr-CA", "fr-CH")) {
            val locale = Locale.forLanguageTag(tag)
            assertEquals(tag, "12,50 €", formatAmount(BigDecimal("12.5"), locale))
            assertEquals(tag, "1234567,00 €", formatAmount(BigDecimal("1234567"), locale))
        }
    }

    @Test
    fun `formats with a point in any other language`() {
        for (tag in listOf("en", "en-US", "de-DE", "es", "ar-EG", "frr")) {
            val locale = Locale.forLanguageTag(tag)
            assertEquals(tag, "12.50 €", formatAmount(BigDecimal("12.5"), locale))
            assertEquals(tag, "1234567.00 €", formatAmount(BigDecimal("1234567"), locale))
        }
    }

    @Test
    fun `does not depend on the default locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
                assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), Locale.ENGLISH))
                assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), Locale.FRENCH))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
