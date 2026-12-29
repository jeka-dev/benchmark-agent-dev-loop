package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
