package com.example.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun acceptsAmountsWithAtMostTwoDecimals() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun refusesOtherAmounts() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.345", "12.500", "12,50", "1 000",
            "1e3", "0x10", "abc", "NaN", "1.2.3", "٣",
        )
        for (text in invalid) assertNull("'$text'", parseAmount(text))
    }

    @Test
    fun formatsWithTwoDecimals() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
    }
}
