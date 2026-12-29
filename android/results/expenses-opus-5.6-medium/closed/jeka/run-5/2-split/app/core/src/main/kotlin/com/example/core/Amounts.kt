package com.example.core

import java.math.BigDecimal

/** The rules on amounts, free of any Android class. Amounts are exact decimals, never floating point. */

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount written as `12`, `12.5` or `12.50`, or null when it is not valid. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let { BigDecimal(it).setScale(2) }?.takeIf { it.signum() > 0 }

/** `12.50 €`, whatever the locale of the device. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"
