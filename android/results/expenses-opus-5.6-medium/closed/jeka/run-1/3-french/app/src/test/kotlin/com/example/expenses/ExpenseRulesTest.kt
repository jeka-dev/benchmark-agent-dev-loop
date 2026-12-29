package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `label is trimmed`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.00")), parseExpense("  Rye bread ", "3"))
    }

    @Test
    fun `expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "3"))
        assertNull(parseExpense("   ", "3"))
        assertNull(parseExpense("Bread", ""))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact`() {
        assertEquals(BigDecimal.ZERO, total(emptyList()))
        assertEquals(BigDecimal("20.30"), total(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals(BigDecimal("100.00"), total(List(1000) { BigDecimal("0.10") }))
    }
}
