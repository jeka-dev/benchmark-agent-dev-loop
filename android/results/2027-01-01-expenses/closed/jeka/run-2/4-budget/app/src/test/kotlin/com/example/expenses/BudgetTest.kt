package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetTest {

    @Test
    fun `warns when the total goes over the budget`() {
        assertTrue(goesOver("0", "100.01"))
        assertTrue(goesOver("99.99", "150"))
        assertTrue(goesOver("100", "100.01"))
    }

    @Test
    fun `a total of exactly the budget is not over it`() {
        assertFalse(goesOver("0", "100"))
        assertFalse(goesOver("99.99", "100.00"))
        assertFalse(goesOver("10", "20"))
    }

    @Test
    fun `does not warn when the total was already over the budget`() {
        assertFalse(goesOver("100.01", "100.02"))
        assertFalse(goesOver("150", "1000"))
    }

    private fun goesOver(before: String, after: String) = goesOverBudget(BigDecimal(before), BigDecimal(after))
}
