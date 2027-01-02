package com.example.core

import java.math.BigDecimal

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns null when the text is not a positive number with at most two decimals. The decimal separator is a point or a
 * comma, whatever the language. The result always has two decimals.
 */
fun parseAmount(text: String): BigDecimal? =
    if (AMOUNT.matches(text)) BigDecimal(text.replace(',', '.')).setScale(2).takeIf { it.signum() > 0 } else null

/** The separator comes from the resources of the app, to be in the same language as its texts. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2).toPlainString().replace(".", decimalSeparator) + " €"
