package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetTest {

    private fun goesOver(before: String, after: String) = goesOverBudget(BigDecimal(before), BigDecimal(after))

    @Test
    fun `goes over the budget above 100 euros only`() {
        assertFalse(goesOver("0", "99.99"))
        assertFalse(goesOver("99.99", "100.00"))
        assertTrue(goesOver("0", "100.01"))
        assertTrue(goesOver("100.00", "100.01"))
        assertTrue(goesOver("100", "250"))
    }

    @Test
    fun `does not go over a budget already exceeded`() {
        assertFalse(goesOver("100.01", "100.02"))
        assertFalse(goesOver("150", "300"))
    }
}
