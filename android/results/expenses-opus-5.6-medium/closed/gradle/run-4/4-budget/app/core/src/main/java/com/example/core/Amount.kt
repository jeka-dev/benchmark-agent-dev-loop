package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * The amount written in [text], or null unless it is a positive number with at most two decimals.
 * The decimals follow a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')) }
        ?.takeIf { it.signum() > 0 }
        ?.setScale(2)

/**
 * [amount] with two decimals, as `12.50 €`, or `12,50 €` when [decimalSeparator] is a comma. It
 * must be a whole number of cents.
 */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String {
    val number = amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()
    return "${number.replace(".", decimalSeparator)} €"
}
