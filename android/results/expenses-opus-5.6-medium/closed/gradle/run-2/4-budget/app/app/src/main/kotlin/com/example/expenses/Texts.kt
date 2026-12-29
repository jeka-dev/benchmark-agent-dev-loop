package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal
import java.util.Locale

/** Follows the language of the texts, which is not always the first one of the device. */
fun Resources.amountText(amount: BigDecimal): String =
    formatAmount(amount, Locale.forLanguageTag(getString(R.string.language)))

fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, amountText(total))
