package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("2.50")), parseExpense("  Rye bread ", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("Total: 0.00 €", formatTotal(emptyList()))
        assertEquals("Total: 20.30 €", formatTotal(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals("Total: 100.00 €", formatTotal(List(1000) { BigDecimal("0.10") }))
        assertEquals(
            "Total: 100000000000000000000.00 €",
            formatTotal(listOf(BigDecimal("99999999999999999999.99"), BigDecimal("0.01"))),
        )
    }
}
