package com.example.expenses

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

/** An expense. The ids increase, so the highest one is the newest. */
@Entity(tableName = "expense")
data class Expense(
    val label: String,
    val amount: BigDecimal,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount typed by the user, or null if it is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Returns the expense typed by the user, or null if the label is blank or the amount not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    return Expense(trimmedLabel, parseAmount(amount) ?: return null)
}

/** Amounts never have more than two decimals, so no rounding takes place. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
