package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT_FORMAT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the positive amount written in [text], with two decimals, or `null` if it is not valid.
 * The decimals follow a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? {
    if (!AMOUNT_FORMAT.matches(text)) return null
    return BigDecimal(text.replace(',', '.')).setScale(2).takeIf { it.signum() > 0 }
}

/** Formats as `12.50 €`, or `12,50 €`, according to the [decimalSeparator] of the language of the application. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace(".", decimalSeparator) + " €"
