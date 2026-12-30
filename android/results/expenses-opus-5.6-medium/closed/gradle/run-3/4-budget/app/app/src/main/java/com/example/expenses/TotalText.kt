package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

/** The total, as `Total: 20.30 €`, in the language of the resources. */
fun Resources.totalText(total: BigDecimal): String =
    getString(R.string.total, formatAmount(total, getString(R.string.decimal_separator)))
