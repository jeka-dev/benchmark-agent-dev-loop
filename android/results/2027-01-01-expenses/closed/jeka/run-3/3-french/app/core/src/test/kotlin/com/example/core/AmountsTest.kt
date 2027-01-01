package com.example.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals, after a point or a comma`() {
        val expected = mapOf(
            "12" to "12", "12.5" to "12.5", "12,5" to "12.5", "12.50" to "12.50", "12,50" to "12.50",
            "0.01" to "0.01", "0,01" to "0.01", "99999999999999999999,99" to "99999999999999999999.99",
        )
        expected.forEach { (text, amount) -> assertEquals(BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.345", "12,345", "12.", "12,", ".5", ",5", "1e3", "1.2.3",
            "1,2,3", "1,234.50", "1.234,50", "1 234", "abc", "12 €", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `shows two decimals, after the separator of the language`() {
        assertEquals("12.00 €", formatAmount(BigDecimal("12"), "."))
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("0,00 €", formatAmount(BigDecimal.ZERO, ","))
        assertEquals("99999999999999999999,99 €", formatAmount(BigDecimal("99999999999999999999.99"), ","))
    }
}
