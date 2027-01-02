package com.example.expenses

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.parseAmount
import java.math.BigDecimal

/** An expense. Ids increase with each insertion and are never reused, so they give the order of creation. */
@Entity(tableName = "expense")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: BigDecimal,
)

/** Returns the expense described by what the user typed, or `null` if the label or the amount is not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    val trimmedLabel = label.trim()
    val parsedAmount = parseAmount(amount)
    if (trimmedLabel.isEmpty() || parsedAmount == null) return null
    return Expense(label = trimmedLabel, amount = parsedAmount)
}

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
