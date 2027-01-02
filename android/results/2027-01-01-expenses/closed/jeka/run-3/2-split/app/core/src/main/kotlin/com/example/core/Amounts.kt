package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] and not \d, which also matches the digits of other scripts on Android.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount, or null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Shows [amount], which has at most two decimals, as `12.50 €`. */
fun formatAmount(amount: BigDecimal): String =
    "${amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()} €"
