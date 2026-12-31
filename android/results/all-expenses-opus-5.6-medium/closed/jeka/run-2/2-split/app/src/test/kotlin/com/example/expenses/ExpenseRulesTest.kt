package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `total is exact`() {
        fun expenses(vararg amounts: String) = amounts.map { Expense(label = "x", amount = BigDecimal(it)) }

        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("20.30 €", formatAmount(total(expenses("12.50", "7.80"))))
        assertEquals("100.00 €", formatAmount(total(List(1000) { expenses("0.10").single() })))
        assertEquals(
            "100000000000000000000.00 €",
            formatAmount(total(expenses("99999999999999999999.99", "0.01"))),
        )
    }
}
