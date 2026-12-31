package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT_PATTERN = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount written in [text], or null if it is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Same format whatever the language of the device, as `12.50 €`. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
