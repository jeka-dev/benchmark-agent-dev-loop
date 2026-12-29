package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

/** The total, as shown on screen and in the notification. */
fun Resources.totalText(total: BigDecimal): String =
    getString(R.string.total, formatAmount(total, getString(R.string.decimal_separator)))
