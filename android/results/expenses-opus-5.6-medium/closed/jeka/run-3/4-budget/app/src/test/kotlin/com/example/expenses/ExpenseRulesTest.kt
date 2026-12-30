package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExpenseRulesTest {
    @Test
    fun trimsTheLabel() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.20")), parseExpense("  Rye bread ", "3.20"))
    }

    @Test
    fun rejectsABlankLabelOrAnInvalidAmount() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun totalIsExact() {
        assertEquals(BigDecimal.ZERO, total(emptyList()))
        assertEquals(BigDecimal("20.30"), total(listOf(BigDecimal("12.5"), BigDecimal("7.80"))))
        assertEquals(BigDecimal("100.0"), total(List(1000) { BigDecimal("0.1") }))
    }

    @Test
    fun warnsOnlyWhenTheTotalGoesOverTheBudget() {
        fun check(before: String, after: String) = goesOverBudget(BigDecimal(before), BigDecimal(after))
        assertTrue(check("0", "100.01"))
        assertTrue(check("99.99", "150"))
        assertTrue(check("100", "100.01"))
        assertTrue(check("100.00", "100.01"))
        assertFalse(check("0", "99.99"))
        assertFalse(check("0", "100"))
        assertFalse(check("99.5", "100.00"))
        assertFalse(check("100.01", "100.02"))
        assertFalse(check("150", "200"))
    }
}
