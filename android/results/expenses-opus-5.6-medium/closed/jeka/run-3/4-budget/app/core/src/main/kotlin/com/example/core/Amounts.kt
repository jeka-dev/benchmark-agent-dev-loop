package com.example.core

import android.content.res.Resources
import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] rather than \d, which also matches non-ASCII digits on Android.
private val AMOUNT_FORMAT = Regex("[0-9]+([.,][0-9]{1,2})?")

/**
 * Returns the amount if it is a positive number with at most two decimals, or null.
 * The decimals follow a point or a comma, whatever the language.
 */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_FORMAT::matches)
        ?.let { BigDecimal(it.replace(',', '.')) }
        ?.takeIf { it.signum() > 0 }

/** Always two decimals. */
fun formatAmount(amount: BigDecimal, decimalSeparator: String): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace(".", decimalSeparator) + " €"

/** The amount in the language of these resources, so always the same as the texts around it. */
fun Resources.formatAmount(amount: BigDecimal): String =
    formatAmount(amount, getString(R.string.decimal_separator))
