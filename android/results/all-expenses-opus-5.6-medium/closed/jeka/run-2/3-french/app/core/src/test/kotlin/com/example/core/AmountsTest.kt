package com.example.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        val expected = mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "99999999999999999999.99" to "99999999999999999999.99",
        )
        expected.forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `accepts a comma as well as a point`() {
        listOf("12,5", "12,50", "12.5", "12.50").forEach {
            assertEquals(it, BigDecimal("12.50"), parseAmount(it))
        }
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.345", "12.500", "12,", ",5", "12,345", "1.2.3", "1,2,3", "1,234.50", "1.234,50",
            "1e3", "abc", "12 €", "1 000", " 12", "12\n", "NaN", "0x10", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals`() {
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
