package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount typed by the user, or null if it is not a positive number with at most two decimals.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.replace(',', '.')?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/**
 * Shows [amount], which must not have more than two significant decimals, as `12.50 €`.
 * [decimalSeparator] comes from the resources of the application, to be in the same language as its texts.
 */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace(".", decimalSeparator) + " €"
