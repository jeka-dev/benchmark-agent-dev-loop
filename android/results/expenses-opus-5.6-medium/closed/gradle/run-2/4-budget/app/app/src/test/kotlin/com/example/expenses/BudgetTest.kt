package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetTest {

    private fun assertGoesOver(expected: Boolean, before: String, after: String) =
        assertEquals("$before to $after", expected, goesOverBudget(BigDecimal(before), BigDecimal(after)))

    @Test
    fun `goes over the budget above 100`() {
        assertGoesOver(true, "0.00", "100.01")
        assertGoesOver(true, "99.99", "250.00")
        assertGoesOver(true, "100.00", "100.01")
    }

    @Test
    fun `exactly 100 is not over the budget`() {
        assertGoesOver(false, "0.00", "100.00")
        assertGoesOver(false, "99.99", "100.00")
    }

    @Test
    fun `is already over the budget`() {
        assertGoesOver(false, "100.01", "100.02")
        assertGoesOver(false, "100.02", "100.01")
        assertGoesOver(false, "100.01", "100.00")
    }
}
