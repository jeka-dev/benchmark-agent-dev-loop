package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {

    @Test
    fun `amounts with at most two decimals are valid`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
        assertEquals(BigDecimal("99999999999999999999.99"), parseAmount("99999999999999999999.99"))
    }

    @Test
    fun `the decimals can follow a comma`() {
        assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
    }

    @Test
    fun `other amounts are not valid`() {
        val texts = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.505", "12.500", "12.", ".5", ".",
            "12,", ",5", ",", "12,505", "1,000", "1,234.50", "1.234,50", "1,2,3", "12;5",
            "1 000", "1.2.3", "1e3", "0x1F", "abc", "NaN", "12 €", "12\n", "١٢",
        )
        for (text in texts) assertNull("<$text>", parseAmount(text))
    }

    @Test
    fun `amounts are shown with two decimals with a point in any locale`() {
        val locale = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), "."))
                assertEquals("0.00 €", formatAmount(BigDecimal.ZERO, "."))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `amounts are shown with a comma`() {
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
        assertEquals("0,01 €", formatAmount(BigDecimal("0.01"), ","))
    }
}
