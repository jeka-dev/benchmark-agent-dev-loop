package com.example.core

import java.math.BigDecimal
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
    }

    @Test
    fun `accepts a comma as well as a point`() {
        assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
    }

    @Test
    fun `rejects other amounts`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.345", "12,345", "12.500", "12.", "12,", ".5", ",5", "1e3",
            "1 000", "1,000.50", "1.000,50", "1,2,3", "1.2.3", "1.,5", "abc", "NaN",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the currency`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO, "."))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), "."))
    }

    @Test
    fun `formats with a comma`() {
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
    }
}
