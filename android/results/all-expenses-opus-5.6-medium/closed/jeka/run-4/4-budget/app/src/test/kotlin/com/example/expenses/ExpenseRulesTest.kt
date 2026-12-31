package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `keeps the label without leading and trailing spaces`() {
        assertEquals(ExpenseInput("Fresh bread", BigDecimal("2.30")), parseExpense("  Fresh bread ", "2.3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense("   ", "12"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", "12.345"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals(BigDecimal.ZERO, totalOf(emptyList()))
        assertEquals(BigDecimal("0.30"), totalOf(expenses("0.10", "0.20")))
        assertEquals(BigDecimal("100.00"), totalOf(List(10_000) { expense("0.01") }))
        assertEquals(BigDecimal("100000000000000000000.00"), totalOf(expenses("99999999999999999999.99", "0.01")))
    }

    @Test
    fun `goes over the budget only when the total crosses it`() {
        assertTrue(goesOverBudget(BigDecimal("0"), BigDecimal("100.01")))
        assertTrue(goesOverBudget(BigDecimal("99.99"), BigDecimal("150.00")))
        assertTrue(goesOverBudget(BigDecimal("100.00"), BigDecimal("100.01")))
    }

    @Test
    fun `a total of exactly the budget is not over it`() {
        assertFalse(goesOverBudget(BigDecimal("0"), BigDecimal("100")))
        assertFalse(goesOverBudget(BigDecimal("99.99"), BigDecimal("100.00")))
    }

    @Test
    fun `does not go over the budget again when it is already exceeded`() {
        assertFalse(goesOverBudget(BigDecimal("100.01"), BigDecimal("100.02")))
        assertFalse(goesOverBudget(BigDecimal("150.00"), BigDecimal("250.00")))
    }

    private fun expenses(vararg amounts: String) = amounts.map(::expense)

    private fun expense(amount: String) = Expense(label = "x", amount = parseAmount(amount)!!)
}
