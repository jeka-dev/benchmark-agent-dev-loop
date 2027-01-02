package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class BudgetTest {

    private fun assertGoesOver(expected: Boolean, before: String, after: String) =
        assertEquals("$before -> $after", expected, TotalChange(BigDecimal(before), BigDecimal(after)).goesOverBudget)

    @Test
    fun `tells when the total goes over the budget`() {
        assertGoesOver(true, "0", "100.01")
        assertGoesOver(true, "99.99", "100.01")
        assertGoesOver(true, "100.00", "100.01")
    }

    @Test
    fun `a total of exactly the budget is not over it`() {
        assertGoesOver(false, "0", "99.99")
        assertGoesOver(false, "0", "100")
        assertGoesOver(false, "99.50", "100.00")
    }

    @Test
    fun `tells nothing when the total was already over the budget`() {
        assertGoesOver(false, "100.01", "100.02")
        assertGoesOver(false, "150", "200")
    }
}
