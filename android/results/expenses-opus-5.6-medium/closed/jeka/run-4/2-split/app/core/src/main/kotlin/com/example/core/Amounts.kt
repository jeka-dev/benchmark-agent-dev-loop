package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount, with a scale of 2, or null when it is not a positive number with at most two decimals. */
fun parseAmount(input: String): BigDecimal? =
    input.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Does not depend on the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
