package com.example.expenses

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("0.00 €", formatAmount(totalOf(emptyList())))
        assertEquals("0.30 €", formatAmount(totalOf(expenses("0.10", "0.20"))))
        assertEquals("100.00 €", formatAmount(totalOf(List(10_000) { expense("0.01") })))
        assertEquals("100000000000000000000.00 €", formatAmount(totalOf(expenses("99999999999999999999.99", "0.01"))))
    }

    private fun expenses(vararg amounts: String) = amounts.map(::expense)

    private fun expense(amount: String) = Expense(label = "x", amount = parseAmount(amount)!!)
}
