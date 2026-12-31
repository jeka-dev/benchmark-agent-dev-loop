package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `trims the label`() {
        assertEquals(ExpenseInput("Brown bread", BigDecimal("2.50")), parseExpense("  Brown bread \t", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `the same expense is recorded with a comma or a point`() {
        assertEquals(parseExpense("Bread", "12.5"), parseExpense("Bread", "12,50"))
    }

    @Test
    fun `total is exact`() {
        fun expenses(vararg amounts: String) = amounts.map { Expense(label = "x", amount = BigDecimal(it)) }

        assertEquals(BigDecimal.ZERO, total(emptyList()))
        assertEquals(BigDecimal("20.30"), total(expenses("12.50", "7.80")))
        assertEquals(BigDecimal("100.00"), total(List(1000) { expenses("0.10").single() }))
        assertEquals(
            BigDecimal("100000000000000000000.00"),
            total(expenses("99999999999999999999.99", "0.01")),
        )
    }

    private fun goesOver(before: String, after: String) = goesOverBudget(BigDecimal(before), BigDecimal(after))

    @Test
    fun `warns when the total goes over the budget`() {
        assertTrue(goesOver("0", "100.01"))
        assertTrue(goesOver("99.99", "100.01"))
        assertTrue("exactly the budget is not over it", goesOver("100.00", "100.01"))
    }

    @Test
    fun `does not warn up to the budget`() {
        assertFalse(goesOver("0", "99.99"))
        assertFalse(goesOver("0", "100"))
        assertFalse(goesOver("99.99", "100.00"))
    }

    @Test
    fun `does not warn again while the total stays over the budget`() {
        assertFalse(goesOver("100.01", "100.02"))
        assertFalse(goesOver("150.00", "1000.00"))
    }
}
