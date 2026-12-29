package com.example.core

import android.content.res.Resources
import java.math.BigDecimal

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount, with a scale of 2, or null if [text] is not a positive number with at most two decimals.
 * The decimals come after a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats with two decimals, as `12.50 €` when [decimalSeparator] is a point. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    "${amount.setScale(2).toPlainString().replace(".", decimalSeparator)} €"

/**
 * Formats as `12,50 €` in French, and as `12.50 €` in any other language.
 * The separator is a resource, so that it is always in the language of the texts around the amount.
 */
fun Resources.formatAmount(amount: BigDecimal): String =
    formatAmount(amount, getString(R.string.core_decimal_separator))
