package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT_FORMAT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the positive amount written in [text], with two decimals, or `null` if it is not valid. */
fun parseAmount(text: String): BigDecimal? {
    if (!AMOUNT_FORMAT.matches(text)) return null
    return BigDecimal(text).setScale(2).takeIf { it.signum() > 0 }
}

/** Formats as `12.50 €`, whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
