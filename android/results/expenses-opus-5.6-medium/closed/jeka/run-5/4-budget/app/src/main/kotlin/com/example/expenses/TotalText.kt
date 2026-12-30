package com.example.expenses

import android.content.res.Resources
import com.example.core.formatAmount
import java.math.BigDecimal

/** `Total: 20.30 €`, in the language of the application, for the screen and the notification. */
fun Resources.totalText(total: BigDecimal): String = getString(R.string.total, formatAmount(total))
