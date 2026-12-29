package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val INTEGER = Regex("[0-9]+")

/** Returns the number of people, or null if [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)
        ?.let { BigDecimal(it) }
        ?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent, or null if [amount] or [people] is not valid. */
fun splitBill(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    val count = parsePeople(people) ?: return null
    return total.divide(count, 2, RoundingMode.CEILING)
}
