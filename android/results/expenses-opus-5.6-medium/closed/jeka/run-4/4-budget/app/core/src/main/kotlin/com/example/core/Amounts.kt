package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * The amount, with a scale of 2, or null when it is not a positive number with at most two decimals.
 * The decimal separator is a point or a comma, whatever the language.
 */
fun parseAmount(input: String): BigDecimal? =
    input.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it.replace(',', '.')).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Depends on [decimalSeparator] only, not on the default locale. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace(".", decimalSeparator) + " €"
