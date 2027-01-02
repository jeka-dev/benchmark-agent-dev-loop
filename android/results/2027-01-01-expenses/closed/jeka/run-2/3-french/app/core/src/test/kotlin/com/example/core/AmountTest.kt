package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `accepts a comma as well as a point`() {
        assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
    }

    @Test
    fun `rejects any other amount`() {
        val invalid = listOf(
            "", " ", "abc", "0", "0.00", "0,00", "-1", "+1", "12.345", "12,345", "12.500", "12.", "12,", ".5", ",5",
            ".", ",", "1.2.3", "1,2,3", "1,234.50", "1.234,50", "1e3", "0x1", "12 ", "1 2", "12\n", "NaN", "١٢",
        )
        for (text in invalid) assertNull("'$text'", parseAmount(text))
    }

    @Test
    fun `formats with a comma in French`() {
        for (locale in listOf(Locale.FRENCH, Locale.FRANCE, Locale.CANADA_FRENCH)) {
            assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), locale))
            assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), locale))
        }
    }

    @Test
    fun `formats with a point in any other language`() {
        for (locale in listOf(Locale.US, Locale.GERMANY, Locale.forLanguageTag("ar-EG"))) {
            assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), locale))
            assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), locale))
        }
    }
}
