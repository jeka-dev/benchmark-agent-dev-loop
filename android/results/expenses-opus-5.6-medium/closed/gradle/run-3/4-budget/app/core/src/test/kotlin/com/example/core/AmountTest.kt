package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {
    @Test
    fun `accepts a positive amount with at most two decimals`() {
        val valid = mapOf(
            "12" to "12.00",
            "12.5" to "12.50",
            "12.50" to "12.50",
            "12,5" to "12.50",
            "12,50" to "12.50",
            "0,01" to "0.01",
            "0.01" to "0.01",
            "007" to "7.00",
            "99999999999999999999.99" to "99999999999999999999.99",
        )
        valid.forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "12,345", "12,", ",5", ",", "0,00",
            "1.2.3", "1,2,3", "1,234.50", "1.234,50", "12.,5",
            "1e3", "1E1", "abc", "12 €", " 12", "12\n", "1 000", "0x10", "NaN", "Infinity", "١٢",
        )
        invalid.forEach { assertNull("<$it>", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the given separator in every locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
                assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), "."))
                assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
