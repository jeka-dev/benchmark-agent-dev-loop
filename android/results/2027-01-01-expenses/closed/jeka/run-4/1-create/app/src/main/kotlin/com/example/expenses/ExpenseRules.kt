package com.example.expenses

import java.math.BigDecimal

/** What the user typed, once validated. The amount always has two decimals. */
data class NewExpense(val label: String, val amount: BigDecimal)

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim()
    val parsedAmount = parseAmount(amount)
    return if (trimmedLabel.isEmpty() || parsedAmount == null) null else NewExpense(trimmedLabel, parsedAmount)
}

/** Returns null when the text is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    if (AMOUNT.matches(text)) BigDecimal(text).setScale(2).takeIf { it.signum() > 0 } else null

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal("0.00"), BigDecimal::add)

/** Same format whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String = amount.setScale(2).toPlainString() + " €"
