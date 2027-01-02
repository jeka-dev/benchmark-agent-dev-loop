package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12"), parseAmount("12"))
        assertEquals(BigDecimal("12.5"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.345", "12.", ".5", ".", "1.2.3", "12,345", "12,", ",5", ",", "1,2,3", "1,234.50", "1.234,50", "1e3", "1 000", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `formats amounts with two decimals`() {
        assertEquals("12.00 €", formatAmount(BigDecimal("12"), "."))
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO, "."))
        assertEquals("12345678901234567890.12 €", formatAmount(BigDecimal("12345678901234567890.12"), "."))
    }

    @Test
    fun `reads a comma as a point`() {
        assertEquals(BigDecimal("12.5"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
        assertNull(parseAmount("0,00"))
    }

    @Test
    fun `formats amounts with the separator of the language`() {
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
    }
}
