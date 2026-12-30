package com.example.core

import java.math.BigDecimal

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * The amount written in [text], or null unless it is a positive number with at most two decimals.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** For example `12.50 €`, or `12,50 €`: [decimalSeparator] is the one of the language of the texts. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    "${amount.setScale(2).toPlainString().replace(".", decimalSeparator)} €"
