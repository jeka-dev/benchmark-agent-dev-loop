package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount typed by the user, or null if it is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Shows [amount], which must not have more than two significant decimals, as `12.50 €`. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
