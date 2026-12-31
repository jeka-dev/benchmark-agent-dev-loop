package com.example.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `amounts with at most two decimals are valid`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `the decimals can be typed after a comma`() {
        assertEquals(BigDecimal("12.50"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12,50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0,01"))
        assertNull(parseAmount("0,00"))
    }

    @Test
    fun `other amounts are not valid`() {
        val invalid = listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.", ".5", "12.505", "12.500", "12,", ",5", "12,505",
            "1.2.3", "1,2,3", "1,234.50", "1.234,50",
            "1e3", "1 000", " 12", "12 ", "12\n", "NaN", "0x1F", "12f", "١٢",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `amounts are shown with two decimals, after the separator of the language`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("0,00 €", formatAmount(BigDecimal.ZERO, ","))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567"), "."))
        assertEquals("1234567,00 €", formatAmount(BigDecimal("1234567"), ","))
    }
}
