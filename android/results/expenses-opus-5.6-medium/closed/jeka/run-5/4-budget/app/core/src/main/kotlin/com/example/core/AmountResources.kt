package com.example.core

import android.content.res.Resources
import java.math.BigDecimal

/** The amount in the language of the texts of the application, which is not always the one of the device. */
fun Resources.formatAmount(amount: BigDecimal): String = formatAmount(amount, getString(R.string.decimal_separator))
