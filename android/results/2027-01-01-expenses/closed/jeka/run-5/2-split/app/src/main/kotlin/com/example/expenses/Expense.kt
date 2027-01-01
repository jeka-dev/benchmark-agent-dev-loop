package com.example.expenses

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.parseAmount
import java.math.BigDecimal

/** An expense. The ids increase, so the highest one is the newest. */
@Entity(tableName = "expense")
data class Expense(
    val label: String,
    val amount: BigDecimal,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

/** Returns the expense typed by the user, or null if the label is blank or the amount not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    return Expense(trimmedLabel, parseAmount(amount) ?: return null)
}

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
