package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

fun Resources.amountText(amount: BigDecimal): String = formatAmount(amount, getString(R.string.decimal_separator))

/** The total, as both the screen and the notification show it. */
fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, amountText(total))
