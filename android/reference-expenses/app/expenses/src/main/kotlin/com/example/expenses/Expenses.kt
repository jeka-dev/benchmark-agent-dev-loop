package com.example.expenses

const val BUDGET = 100_00L

data class Expense(val id: Long, val label: String, val cents: Long)

fun total(expenses: List<Expense>) = expenses.sumOf { it.cents }

/** True when the budget is exceeded, and was not before. */
fun goesOver(before: List<Expense>, after: List<Expense>) = total(before) <= BUDGET && total(after) > BUDGET

/** One expense by line. */
fun toText(expenses: List<Expense>) = expenses.joinToString("\n") { "${it.id} ${it.cents} ${it.label}" }

fun fromText(text: String) = text.lines().filter { it.isNotEmpty() }.map {
    val (id, cents, label) = it.split(" ", limit = 3)
    Expense(id.toLong(), label, cents.toLong())
}
