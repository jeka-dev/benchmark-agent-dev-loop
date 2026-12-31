package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetTest {

    private fun expensesOf(vararg amounts: String) =
        amounts.fold(emptyList<Expense>()) { list, amount -> list.plusExpense("x", amount)!! }

    /** The totals that are notified, when these amounts are added one after the other. */
    private fun warnings(vararg amounts: String): List<String> {
        val lists = amounts.indices.map { expensesOf(*amounts.copyOfRange(0, it + 1)) }
        return (listOf(emptyList<Expense>()) + lists).zipWithNext()
            .filter { (before, after) -> goesOverBudget(before, after) }
            .map { (_, after) -> after.total().toPlainString() }
    }

    @Test
    fun `a total of exactly the budget is not over it`() {
        assertEquals(emptyList<String>(), warnings("60", "40"))
        assertEquals(emptyList<String>(), warnings("99.99"))
    }

    @Test
    fun `warns from one cent over the budget`() {
        assertEquals(listOf("100.01"), warnings("100.01"))
        assertEquals(listOf("100.01"), warnings("60", "40", "0.01"))
    }

    @Test
    fun `does not warn again for the next expenses`() {
        assertEquals(listOf("110.00"), warnings("60", "50", "20", "500"))
    }

    @Test
    fun `warns again once the total came back to the budget or less`() {
        val over = expensesOf("60", "40", "10", "5")
        val stillOver = over.minusExpense(over.first().id)
        assertFalse(goesOverBudget(stillOver, stillOver.plusExpense("x", "1")!!))
        val exactlyBudget = stillOver.minusExpense(stillOver.first().id)
        assertTrue(goesOverBudget(exactlyBudget, exactlyBudget.plusExpense("x", "0.01")!!))
    }

    @Test
    fun `does not warn about a deletion`() {
        val over = expensesOf("200", "50")
        assertFalse(goesOverBudget(over, over.minusExpense(over.first().id)))
    }
}
