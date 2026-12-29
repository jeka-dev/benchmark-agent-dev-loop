package com.example.core

import java.math.BigDecimal

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount written in [text], with two decimals, or null when it is not valid.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats an amount as `12.50 €`, with the [decimalSeparator] of the language of the application. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    "${amount.setScale(2).toPlainString().replace(".", decimalSeparator)} €"
