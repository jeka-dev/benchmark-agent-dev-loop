package com.example.core

import java.math.BigDecimal

// ASCII digits only: on Android, \d also matches the digits of other scripts.
private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Parses a positive number with at most two decimals, after a point or a comma, whatever the
 * language. Returns `null` for anything else. The result always has a scale of 2.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** [decimalSeparator] depends on the language of the application. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    "${amount.setScale(2).toPlainString().replace(".", decimalSeparator)} €"
