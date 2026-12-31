package com.example.core

import java.math.BigDecimal
import java.util.Locale

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount with a scale of 2, or null when [text] is not a positive number with at most two decimals.
 * The decimals come after a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats as `12,50 €` in French, and as `12.50 €` in any other language. */
fun formatAmount(amount: BigDecimal, locale: Locale): String {
    val number = amount.setScale(2).toPlainString()
    return if (locale.language == "fr") "${number.replace('.', ',')} €" else "$number €"
}
