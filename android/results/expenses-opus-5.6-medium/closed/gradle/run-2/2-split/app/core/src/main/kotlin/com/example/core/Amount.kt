package com.example.core

import java.math.BigDecimal

// Not \d: on Android it also matches the digits of other scripts.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/**
 * Returns null unless [text] is a positive number with at most two decimals. The result always has
 * a scale of 2.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Formats as `12.50 €`, whatever the locale. [amount] must not have a fraction of a cent. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"
