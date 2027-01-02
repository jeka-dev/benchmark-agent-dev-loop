package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] and not \d, which accepts the digits of other scripts on Android
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Reads an amount typed with a point or a comma, whatever the language.
 * Returns null if [text] is not a positive number with at most two decimals.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Shows [amount], which has no fraction of a cent, as `12.50 €`, or `12,50 €` if [decimalSeparator] is a comma. */
fun formatAmount(amount: BigDecimal, decimalSeparator: Char): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace('.', decimalSeparator) + " €"
