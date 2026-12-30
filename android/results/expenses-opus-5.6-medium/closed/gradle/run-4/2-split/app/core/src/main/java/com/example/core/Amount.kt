package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount written in [text], or null unless it is a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }?.setScale(2)

/** [amount] with two decimals, as `12.50 €`. It must be a whole number of cents. */
fun formatAmount(amount: BigDecimal): String =
    "${amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()} €"
