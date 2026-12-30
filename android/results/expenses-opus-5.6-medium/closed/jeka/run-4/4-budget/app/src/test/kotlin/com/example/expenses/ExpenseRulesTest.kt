package com.example.expenses

import com.example.core.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExpenseRulesTest {

    @Test
    fun labelIsTrimmed() {
        assertEquals("Rye bread", parseLabel("  Rye bread "))
    }

    @Test
    fun blankLabelIsRejected() {
        listOf("", "   ").forEach { assertNull("'$it'", parseLabel(it)) }
    }

    @Test
    fun expenseNeedsBothFields() {
        assertEquals(Expense(label = "Bread", amount = BigDecimal("1.20")), parseExpense(" Bread ", "1.2"))
        assertNull(parseExpense(" ", "1.2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun totalIsExact() {
        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.80"))
        assertEquals("100.00 €", total(*Array(1000) { "0.10" }))
        assertEquals("99999999999999999999.99 €", total("99999999999999999999.98", "0.01"))
    }

    @Test
    fun budgetIsExceededOnlyWhenTheTotalGoesOverIt() {
        assertOverBudget(true, "0", "100.01")
        assertOverBudget(true, "99.99", "100.01")
        assertOverBudget(true, "100.00", "100.01")
        assertOverBudget(false, "0", "100.00")
        assertOverBudget(false, "50", "99.99")
        assertOverBudget(false, "100.01", "100.02")
        assertOverBudget(false, "250", "300")
    }

    private fun assertOverBudget(expected: Boolean, before: String, after: String) =
        assertEquals("$before -> $after", expected, goesOverBudget(BigDecimal(before), BigDecimal(after)))

    private fun total(vararg amounts: String) =
        formatAmount(totalOf(amounts.map { parseExpense("x", it)!! }), ".")
}
