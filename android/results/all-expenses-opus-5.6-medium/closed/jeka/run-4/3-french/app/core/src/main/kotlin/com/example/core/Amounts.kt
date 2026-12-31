package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

// Not \d, which also matches non-ASCII digits on Android.
private val AMOUNT_PATTERN = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount, with a scale of 2, or null if [text] is not a positive number with at most two decimals.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/**
 * Formats as `12.50 €`, with the given decimal separator. It comes from the resources of the application, for the
 * amounts to be always in the same language as the texts around them.
 */
fun formatAmount(amount: BigDecimal, decimalSeparator: Char): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace('.', decimalSeparator) + " €"
