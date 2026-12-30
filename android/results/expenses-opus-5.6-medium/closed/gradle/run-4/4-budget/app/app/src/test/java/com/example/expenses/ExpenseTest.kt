package com.example.expenses

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseTest {

    @Test
    fun `the label loses only its leading and trailing spaces`() {
        assertEquals(NewExpense("Rye  bread", BigDecimal("2.00")), parseExpense("  Rye  bread ", "2"))
    }

    @Test
    fun `an expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", ""))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `the total is exact to the cent`() {
        fun total(vararg amounts: String) =
            formatAmount(totalOf(amounts.map { Expense(0, "x", parseAmount(it)!!) }), ".")

        assertEquals("0.00 €", total())
        assertEquals("0.30 €", total("0.1", "0.2"))
        assertEquals("20.30 €", total("12.50", "7.8"))
        assertEquals("100.00 €", total(*Array(10_000) { "0.01" }))
        assertEquals("90071992547409930.01 €", total("90071992547409930", "0.01"))
    }

    @Test
    fun `only going over 100 is going over the budget`() {
        fun goesOver(before: String, after: String) =
            goesOverBudget(BigDecimal(before), BigDecimal(after))

        assertTrue(goesOver("0", "100.01"))
        assertTrue(goesOver("100.00", "100.01"))
        assertFalse(goesOver("0", "99.99"))
        assertFalse(goesOver("99.99", "100.00"))
        assertFalse(goesOver("100.01", "100.02"))
        assertFalse(goesOver("100.01", "100.00"))
    }
}
