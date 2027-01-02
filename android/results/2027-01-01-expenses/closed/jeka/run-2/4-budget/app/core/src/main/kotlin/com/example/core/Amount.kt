package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private val AMOUNT_FORMAT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount, with a scale of 2, or `null` if this is not a positive number with at most two decimals.
 * The decimal separator is a comma or a point, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_FORMAT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats as `12,50 €` in French, and as `12.50 €` in any other language. */
fun formatAmount(amount: BigDecimal, locale: Locale): String {
    val number = amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()
    return (if (locale.language == "fr") number.replace('.', ',') else number) + " €"
}
