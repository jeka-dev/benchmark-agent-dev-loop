package com.example.core

import java.math.BigDecimal
import java.util.Locale

// Not \d: on Android it also matches the digits of other scripts.
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns null unless [text] is a positive number with at most two decimals, after a point or a
 * comma whatever the language. The result always has a scale of 2.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/**
 * Formats as `12,50 €` in French, and as `12.50 €` in any other language. [amount] must not have a
 * fraction of a cent.
 */
fun formatAmount(amount: BigDecimal, locale: Locale): String {
    val number = amount.setScale(2).toPlainString()
    return if (locale.language == "fr") "${number.replace('.', ',')} €" else "$number €"
}
