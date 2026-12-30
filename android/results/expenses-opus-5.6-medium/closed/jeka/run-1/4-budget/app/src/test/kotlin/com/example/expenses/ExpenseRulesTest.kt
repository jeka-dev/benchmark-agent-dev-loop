package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseRulesTest {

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
    fun `total is exact`() {
        assertEquals(BigDecimal.ZERO, total(emptyList()))
        assertEquals(BigDecimal("20.30"), total(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals(BigDecimal("100.00"), total(List(1000) { BigDecimal("0.10") }))
    }

    private fun exceeds(before: String, after: String) = exceedsBudget(BigDecimal(before), BigDecimal(after))

    @Test
    fun `budget is exceeded above 100`() {
        assertTrue(exceeds("0", "100.01"))
        assertTrue(exceeds("99.99", "150.00"))
        assertTrue(exceeds("100.00", "100.01"))
        assertFalse(exceeds("0", "99.99"))
    }

    @Test
    fun `total of exactly 100 is not over the budget`() {
        assertFalse(exceeds("50.00", "100.00"))
        assertFalse(exceeds("50.00", "100"))
    }

    @Test
    fun `budget already exceeded is not exceeded again`() {
        assertFalse(exceeds("100.01", "100.02"))
        assertFalse(exceeds("150.00", "300.00"))
    }
}
