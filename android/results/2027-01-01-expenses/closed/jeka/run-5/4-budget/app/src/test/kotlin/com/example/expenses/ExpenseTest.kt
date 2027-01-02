package com.example.expenses

import com.example.core.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExpenseTest {

    @Test
    fun `trims the label`() {
        assertEquals(Expense("Rye bread", BigDecimal("3")), parseExpense("  Rye bread ", "3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "3"))
        assertNull(parseExpense(" \t ", "3"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(emptyList<Expense>().total(), "."))
        assertEquals("100.10 €", formatAmount(List(1001) { Expense("x", BigDecimal("0.10")) }.total(), "."))
        assertEquals(
            "90071992547409.94 €",
            formatAmount(listOf("90071992547409.93", "0.01").map { Expense("x", BigDecimal(it)) }.total(), "."),
        )
    }
}
