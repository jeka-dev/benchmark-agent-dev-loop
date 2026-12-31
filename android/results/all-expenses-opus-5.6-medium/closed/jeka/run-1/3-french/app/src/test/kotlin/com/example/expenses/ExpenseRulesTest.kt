package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `the label is trimmed, and its inner spaces are kept`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.20")), parseExpense("  Rye bread ", "3.2"))
        assertEquals(NewExpense("Pain", BigDecimal("3.20")), parseExpense("Pain", "3,2"))
    }

    @Test
    fun `an expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense("   ", "12"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `the total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(totalOf(emptyList()), "."))
        assertEquals("0.30 €", formatAmount(totalOf(listOf(BigDecimal("0.10"), BigDecimal("0.20"))), "."))
        assertEquals("1000.00 €", formatAmount(totalOf(List(100_000) { BigDecimal("0.01") }), "."))
        assertEquals(
            "99999999999999999999.99 €",
            formatAmount(totalOf(listOf(BigDecimal("99999999999999999999"), BigDecimal("0.99"))), "."),
        )
    }
}
