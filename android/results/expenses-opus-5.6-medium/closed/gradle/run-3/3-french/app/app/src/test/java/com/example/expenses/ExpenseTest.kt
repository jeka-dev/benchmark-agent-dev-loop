package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {
    @Test
    fun `trims the label but keeps its inner spaces`() {
        assertEquals(NewExpense("Rye  bread", BigDecimal("2.50")), parseExpense("  Rye  bread\t", "2.5"))
    }

    @Test
    fun `reads the same expense with a comma or a point`() {
        assertEquals(parseExpense("Bread", "12.5"), parseExpense("Bread", "12,5"))
    }

    @Test
    fun `rejects a blank label or an amount that is not valid`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `total is exact`() {
        fun total(vararg amounts: String) =
            formatAmount(amounts.mapIndexed { i, amount -> Expense(i.toLong(), "x", BigDecimal(amount)) }.total(), ".")

        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.80"))
        assertEquals("0.30 €", total("0.10", "0.20"))
        assertEquals("100.00 €", total(*Array(10_000) { "0.01" }))
        assertEquals("100000000000000000000.00 €", total("99999999999999999999.99", "0.01"))
    }
}
