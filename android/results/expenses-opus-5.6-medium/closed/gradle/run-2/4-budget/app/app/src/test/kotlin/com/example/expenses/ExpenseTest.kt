package com.example.expenses

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    private fun expenses(vararg amounts: String) =
        amounts.mapIndexed { index, amount -> Expense(index + 1L, "Label", parseAmount(amount)!!) }

    @Test
    fun `trims the label`() {
        assertEquals(
            ExpenseInput("Rye  bread", BigDecimal("3.20")),
            parseExpense("  Rye  bread ", "3.2"),
        )
    }

    @Test
    fun `refuses a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "1.234"))
    }

    @Test
    fun `the total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(expenses().total(), Locale.ENGLISH))
        assertEquals("20.30 €", formatAmount(expenses("12.5", "7.80").total(), Locale.ENGLISH))
        assertEquals("20,30 €", formatAmount(expenses("12,5", "7.80").total(), Locale.FRENCH))
        assertEquals("100.00 €", formatAmount(expenses(*Array(1000) { "0.1" }).total(), Locale.ENGLISH))
        assertEquals(
            "90071992547409930.02 €",
            formatAmount(expenses("90071992547409930.01", "0.01").total(), Locale.ENGLISH),
        )
    }
}
