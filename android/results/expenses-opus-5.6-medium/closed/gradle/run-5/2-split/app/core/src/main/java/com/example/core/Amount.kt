package com.example.core

import java.math.BigDecimal

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount written in [text], or null unless it is a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** For example `12.50 €`, in every locale. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"
