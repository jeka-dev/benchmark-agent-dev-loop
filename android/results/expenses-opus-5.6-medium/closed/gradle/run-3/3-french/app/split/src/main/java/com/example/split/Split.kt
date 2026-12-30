package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val PEOPLE = Regex("[0-9]+")

/** Returns the number of people written in [text], or null when it is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(PEOPLE::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent, or null when a field is not valid. */
fun splitBill(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    val count = parsePeople(people) ?: return null
    return total.divide(count, 2, RoundingMode.CEILING)
}
