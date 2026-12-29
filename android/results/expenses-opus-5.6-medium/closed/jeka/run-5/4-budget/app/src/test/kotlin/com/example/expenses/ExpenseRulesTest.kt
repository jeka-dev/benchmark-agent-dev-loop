package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `keeps the label without its leading and trailing spaces`() {
        assertEquals(NewExpense("Fresh bread", BigDecimal("2.50")), parseExpense("  Fresh bread ", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", "1,234"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals(BigDecimal.ZERO, totalOf(emptyList()))
        assertEquals(BigDecimal("0.30"), totalOf(listOf(BigDecimal("0.10"), BigDecimal("0.20"))))
        assertEquals(BigDecimal("1000.00"), totalOf(List(100_000) { BigDecimal("0.01") }))
    }
}
