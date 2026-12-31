package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals(BigDecimal("0"), totalOf(emptyList()))
        assertEquals(BigDecimal("20.30"), totalOf(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals(BigDecimal("100.00"), totalOf(List(1000) { BigDecimal("0.10") }))
        assertEquals(
            BigDecimal("100000000000000000000.00"),
            totalOf(listOf(BigDecimal("99999999999999999999.99"), BigDecimal("0.01"))),
        )
    }

    private fun exceeds(before: String, after: String) = exceedsBudget(BigDecimal(before), BigDecimal(after))

    @Test
    fun `exceeds the budget when the total goes over 100`() {
        assertTrue(exceeds("0", "100.01"))
        assertTrue(exceeds("99.99", "150.00"))
        assertTrue(exceeds("100.00", "100.01"))
    }

    @Test
    fun `does not exceed the budget at exactly 100 or less`() {
        assertFalse(exceeds("0", "99.99"))
        assertFalse(exceeds("0", "100"))
        assertFalse(exceeds("99.99", "100.00"))
    }

    @Test
    fun `does not exceed the budget again when the total was already over`() {
        assertFalse(exceeds("100.01", "100.02"))
        assertFalse(exceeds("150.00", "200.00"))
    }
}
