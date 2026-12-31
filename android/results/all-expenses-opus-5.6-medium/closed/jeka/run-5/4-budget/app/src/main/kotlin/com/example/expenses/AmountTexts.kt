package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal
import java.util.Locale

/** The amount, in the language of the texts. */
fun Resources.amountText(amount: BigDecimal): String =
    formatAmount(amount, Locale.forLanguageTag(getString(R.string.language)))

/** The total, as shown on screen and in the notification. */
fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, amountText(total))
