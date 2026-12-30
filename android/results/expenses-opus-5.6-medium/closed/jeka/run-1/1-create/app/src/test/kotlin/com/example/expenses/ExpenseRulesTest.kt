package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `amount has at most two decimals`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
        assertNull(parseAmount("12.505"))
        assertNull(parseAmount("12.500"))
    }

    @Test
    fun `amount is positive`() {
        listOf("0", "0.0", "0.00", "-1", "-0.01").forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun `amount is a plain number`() {
        listOf("", " ", "abc", "12.", ".5", ".", "1.2.3", "12,5", "1e3", "+5", "12 €", "0x1F", "1 000", "NaN", "١٢")
            .forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun `amount has no upper limit`() {
        val huge = "123456789012345678901234567890.12"
        assertEquals("$huge €", formatAmount(parseAmount(huge)!!))
    }

    @Test
    fun `label is trimmed`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.00")), parseExpense("  Rye bread ", "3"))
    }

    @Test
    fun `expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "3"))
        assertNull(parseExpense("   ", "3"))
        assertNull(parseExpense("Bread", ""))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `amount is shown with two decimals`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
    }

    @Test
    fun `total is exact`() {
        assertEquals("Total: 0.00 €", formatTotal(emptyList()))
        assertEquals("Total: 20.30 €", formatTotal(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals("Total: 100.00 €", formatTotal(List(1000) { BigDecimal("0.10") }))
    }
}
