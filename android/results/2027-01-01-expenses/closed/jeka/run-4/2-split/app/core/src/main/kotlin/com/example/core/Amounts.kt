package com.example.core

import java.math.BigDecimal

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns null when the text is not a positive number with at most two decimals. The result always has two decimals. */
fun parseAmount(text: String): BigDecimal? =
    if (AMOUNT.matches(text)) BigDecimal(text).setScale(2).takeIf { it.signum() > 0 } else null

/** Same format whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String = amount.setScale(2).toPlainString() + " €"
