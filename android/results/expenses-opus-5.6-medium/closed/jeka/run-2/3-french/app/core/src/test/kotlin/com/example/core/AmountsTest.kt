package com.example.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals, after a point or a comma`() {
        mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "12,5" to "12.50", "12,50" to "12.50", "0,01" to "0.01",
            "123456789012345678901234567890.12" to "123456789012345678901234567890.12",
        ).forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.", "12,", ".5", ",5", "12.505", "12,505", "12.500",
            "1,234.50", "1.234,50", "1,2,3", "1.2.3", "12.,5", "1 000", " 12", "12\n", "1e3", "0x10", "abc", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO, "."))
    }
}
