package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "12,5" to "12.50", "12,50" to "12.50", "0,01" to "0.01",
            "99999999999999999999.99" to "99999999999999999999.99",
        ).forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "1.2.3", "1 000",
            "12,345", "12,", ",5", ",", "0,00", "1,2,3", "1,000.50", "1.000,50", "12.,5",
            " 12", "12\n", "1e3", "0x10", "NaN", "abc", "12€", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the given separator, whatever the locale`() {
        val locale = Locale.getDefault()
        try {
            listOf("en-US", "fr-FR", "ar-EG").forEach {
                Locale.setDefault(Locale.forLanguageTag(it))
                assertEquals("1234.50 €", formatAmount(BigDecimal("1234.5"), "."))
                assertEquals("1234,50 €", formatAmount(BigDecimal("1234.5"), ","))
                assertEquals("0,00 €", formatAmount(BigDecimal.ZERO, ","))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }
}
