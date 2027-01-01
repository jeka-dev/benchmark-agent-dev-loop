package com.example.expenses

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun trimsTheLabel() {
        assertEquals(ExpenseInput("Rye bread", BigDecimal("2.00")), parseExpense("  Rye bread ", "2"))
    }

    @Test
    fun refusesABlankLabelOrAnInvalidAmount() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun totalIsExact() {
        fun total(vararg amounts: String) =
            formatAmount(totalOf(amounts.map { Expense(label = "x", amount = parseAmount(it)!!) }), '.')

        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.8"))
        assertEquals("100.00 €", total(*Array(1000) { "0.1" }))
        assertEquals("100000000000000000000.01 €", total("100000000000000000000", "0.01"))
    }

    private fun goesOver(before: String, after: String) =
        TotalChange(BigDecimal(before), BigDecimal(after)).goesOverBudget

    @Test
    fun goesOverTheBudgetAboveOneHundred() {
        assertTrue(goesOver("0", "100.01"))
        assertTrue(goesOver("99.99", "250.00"))
        assertFalse(goesOver("0", "99.99"))
    }

    @Test
    fun exactlyTheBudgetIsNotOverIt() {
        assertFalse(goesOver("50.00", "100.00"))
        assertTrue(goesOver("100.00", "100.01"))
    }

    @Test
    fun doesNotGoOverTheBudgetTwice() {
        assertFalse(goesOver("100.01", "120.00"))
    }
}
