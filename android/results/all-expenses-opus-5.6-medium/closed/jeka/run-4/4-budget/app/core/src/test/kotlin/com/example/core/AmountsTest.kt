package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
        assertEquals(BigDecimal("99999999999999999999.99"), parseAmount("99999999999999999999.99"))
    }

    @Test
    fun `accepts a comma as well as a point`() {
        assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
        assertNull(parseAmount("0,00"))
    }

    @Test
    fun `rejects other amounts`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "1.2.3", "12,", ",5", "12,345", "1,234.50", "1.234,50", "1,2,3",
            "1e3", "1 000", " 12", "12\n", "abc", "NaN", "0x10", "١٢",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the given separator, whatever the default locale`() {
        val locale = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE).forEach {
                Locale.setDefault(it)
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), '.'))
                assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ','))
                assertEquals("0,00 €", formatAmount(BigDecimal.ZERO, ','))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), '.'))
                assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ','))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }
}
