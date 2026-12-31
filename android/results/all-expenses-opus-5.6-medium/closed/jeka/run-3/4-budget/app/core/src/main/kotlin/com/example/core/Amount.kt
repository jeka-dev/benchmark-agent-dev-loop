package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount with a scale of 2, or null when [text] is not a positive number with at most two decimals.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** As `12.50 €`, or `12,50 €`: the separator depends on the language of the texts around. */
fun formatAmount(amount: BigDecimal, decimalSeparator: Char): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace('.', decimalSeparator) + " €"
