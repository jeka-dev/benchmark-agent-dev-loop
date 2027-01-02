package com.example.expenses

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

/** An expense. Ids increase with each insertion and are never reused, so they give the order of creation. */
@Entity(tableName = "expense")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: BigDecimal,
)

private val AMOUNT_FORMAT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the expense described by what the user typed, or `null` if the label or the amount is not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    val trimmedLabel = label.trim()
    val parsedAmount = parseAmount(amount)
    if (trimmedLabel.isEmpty() || parsedAmount == null) return null
    return Expense(label = trimmedLabel, amount = parsedAmount)
}

/** Returns the amount, with a scale of 2, or `null` if this is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_FORMAT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats as `12.50 €`, whatever the locale of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
