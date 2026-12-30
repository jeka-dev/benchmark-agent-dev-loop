package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensesTest {
    private val rent = Expense(1, "The rent", BUDGET)
    private val gum = Expense(2, "Gum", 1)

    @Test
    fun keepsTheExpenses() = assertEquals(listOf(gum, rent), fromText(toText(listOf(gum, rent))))

    @Test
    fun tellsWhenTheBudgetIsExceeded() {
        assertFalse(goesOver(emptyList(), listOf(rent)))
        assertTrue(goesOver(listOf(rent), listOf(gum, rent)))
        assertFalse(goesOver(listOf(gum, rent), listOf(gum, gum, rent)))
    }
}
