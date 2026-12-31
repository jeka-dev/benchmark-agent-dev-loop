package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

fun Resources.amountText(amount: BigDecimal): String =
    formatAmount(amount, getString(R.string.decimal_separator).single())

/** The total, as shown on screen and in the notification. */
fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, amountText(total))
