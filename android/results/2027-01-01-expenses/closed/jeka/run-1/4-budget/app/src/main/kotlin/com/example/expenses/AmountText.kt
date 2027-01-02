package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

/** The separator is a resource, so that it always goes with the language of the texts. */
fun Resources.amountText(amount: BigDecimal): String =
    formatAmount(amount, getString(R.string.decimal_separator).single())

fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, amountText(total))
