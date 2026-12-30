package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] rather than \d, which also matches non-ASCII digits on Android.
private val AMOUNT_FORMAT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount if it is a positive number with at most two decimals, or null. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_FORMAT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Always a dot and two decimals, whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
