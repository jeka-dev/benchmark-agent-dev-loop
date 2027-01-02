package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `trims the label`() {
        assertEquals(ExpenseInput("Rye bread", BigDecimal("3.2")), parseExpense("  Rye bread ", "3.2"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        fun check(expected: String, amounts: List<String>) =
            assertEquals(0, BigDecimal(expected).compareTo(total(amounts.map(::BigDecimal))))
        check("0", emptyList())
        check("20.30", listOf("12.50", "7.8"))
        check("100", List(1000) { "0.1" })
        check("90071992547409.94", listOf("90071992547409.93", "0.01"))
    }

    @Test
    fun `warns when the total goes over the budget`() {
        fun check(expected: Boolean, before: String, after: String) =
            assertEquals("$before -> $after", expected, goesOverBudget(BigDecimal(before), BigDecimal(after)))
        check(true, "0", "100.01")
        check(true, "99.99", "150")
        check(true, "100.00", "100.01")
        check(false, "0", "99.99")
        check(false, "99", "100")
        check(false, "99", "100.00")
        check(false, "100.01", "100.02")
        check(false, "150", "100.01")
    }
}
