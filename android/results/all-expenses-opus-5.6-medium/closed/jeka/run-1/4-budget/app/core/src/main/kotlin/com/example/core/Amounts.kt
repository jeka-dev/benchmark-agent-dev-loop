package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT_PATTERN = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount written in [text], or null if it is not a positive number with at most two decimals.
 * The decimals come after a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/**
 * Returns [amount] with two decimals, as `12.50 €`.
 *
 * @param decimalSeparator depends on the language of the texts around the amount, so it is translated with them,
 * rather than taken from the default locale, which may be a language the application is not translated into.
 */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace(".", decimalSeparator) + " €"
