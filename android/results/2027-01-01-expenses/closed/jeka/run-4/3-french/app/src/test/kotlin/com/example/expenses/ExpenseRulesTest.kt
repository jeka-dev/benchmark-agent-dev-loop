package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Brown bread", BigDecimal("2.30")), parseExpense("  Brown bread ", "2.3"))
    }

    @Test
    fun `records the same expense with a comma or a point`() {
        assertEquals(parseExpense("Bread", "12.5"), parseExpense("Bread", "12,5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact`() {
        assertEquals(BigDecimal("0.00"), total(emptyList()))
        assertEquals(BigDecimal("0.30"), total(listOf(BigDecimal("0.10"), BigDecimal("0.20"))))
        assertEquals(BigDecimal("100.00"), total(List(10_000) { BigDecimal("0.01") }))
        // More than a Long of cents
        val huge = BigDecimal("99999999999999999999.99")
        assertEquals(BigDecimal("100000000000000000000.00"), total(listOf(huge, BigDecimal("0.01"))))
    }
}
