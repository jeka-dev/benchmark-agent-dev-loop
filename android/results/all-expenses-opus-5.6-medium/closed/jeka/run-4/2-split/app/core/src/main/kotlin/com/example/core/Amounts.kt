package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

// Not \d, which also matches non-ASCII digits on Android.
private val AMOUNT_PATTERN = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount, with a scale of 2, or null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats as `12.50 €`, whatever the locale. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
