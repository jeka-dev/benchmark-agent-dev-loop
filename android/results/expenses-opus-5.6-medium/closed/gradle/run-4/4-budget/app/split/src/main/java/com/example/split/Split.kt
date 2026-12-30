package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** The number of people written in [text], or null unless it is an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/**
 * What each person pays, rounded up to the next cent, or null when one of the two fields is not
 * valid.
 */
fun splitBill(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    val count = parsePeople(people) ?: return null
    return total.divide(count, 2, RoundingMode.CEILING)
}
