package com.example.expenses

import android.content.res.Resources
import androidx.annotation.StringRes
import com.example.core.Money

/** The text [id], with [money] written as in the language of that text. */
fun Resources.moneyText(@StringRes id: Int, money: Money): String =
    getString(id, money.format(getString(R.string.decimal_separator)))
