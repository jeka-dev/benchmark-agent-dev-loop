package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetTest {

    @Test
    fun `goes over the budget above 100 only`() {
        assertEquals(false, goesOver("0.00", "99.99"))
        assertEquals(false, goesOver("0.00", "100.00"))
        assertEquals(true, goesOver("0.00", "100.01"))
        assertEquals(true, goesOver("100.00", "100.01"))
    }

    @Test
    fun `does not go over the budget again when already over it`() {
        assertEquals(false, goesOver("100.01", "120.00"))
    }

    private fun goesOver(before: String, after: String) =
        TotalChange(BigDecimal(before), BigDecimal(after)).goesOverBudget
}
