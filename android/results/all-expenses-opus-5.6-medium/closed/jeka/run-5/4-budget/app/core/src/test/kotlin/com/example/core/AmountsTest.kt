package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    private val locales = listOf(Locale.US, Locale.FRANCE, Locale.GERMANY, Locale.forLanguageTag("ar-EG"))

    private fun withEachDefaultLocale(block: () -> Unit) {
        val locale = Locale.getDefault()
        try {
            locales.forEach {
                Locale.setDefault(it)
                block()
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `accepts positive amounts with at most two decimals, after a point or a comma`() = withEachDefaultLocale {
        val expected = mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "12,5" to "12.50", "12,50" to "12.50", "0,01" to "0.01",
            "99999999999999999999.99" to "99999999999999999999.99",
            "99999999999999999999,99" to "99999999999999999999.99",
        )
        expected.forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.345", "12,345", "12.500", "12.", "12,", ".5", ",5", "1e3",
            "1 000", "1.2.3", "1,2,3", "1,234.50", "1.234,50", "12.,5", "abc", "NaN", "12 €", "12\n", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `formats with a comma in French only`() = withEachDefaultLocale {
        listOf(Locale.FRANCE, Locale.FRENCH, Locale.CANADA_FRENCH).forEach {
            assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), it))
            assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), it))
        }
        listOf(Locale.US, Locale.GERMANY, Locale.forLanguageTag("ar-EG"), Locale.ROOT).forEach {
            assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), it))
            assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), it))
        }
    }
}
