package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {
    @Test
    fun `accepts positive numbers with at most two decimals`() {
        mapOf(
            "12" to "12.00",
            "12.5" to "12.50",
            "12.50" to "12.50",
            "12,5" to "12.50",
            "12,50" to "12.50",
            "0,01" to "0.01",
            "0.01" to "0.01",
            "007" to "7.00",
            "99999999999999999999.99" to "99999999999999999999.99",
        ).forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects everything else`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", "1.2.3",
            "12,", ",5", "12,345", "0,00", "1,2,3", "1,234.50", "1.234,50", "1e3", "abc", "NaN", " 12", "12 ", "12\n", "0x10", "١٢",
        ).forEach { assertNull("<$it>", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the given separator`() {
        val default = Locale.getDefault()
        try {
            for (locale in listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG"))) {
                Locale.setDefault(locale)
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
                assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
                assertEquals("0.00 €", formatAmount(BigDecimal.ZERO, "."))
                assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
