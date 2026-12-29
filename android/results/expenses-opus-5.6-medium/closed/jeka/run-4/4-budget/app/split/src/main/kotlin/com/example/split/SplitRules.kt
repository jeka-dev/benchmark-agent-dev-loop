package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** The number of people, or null when it is not an integer above zero. */
fun parsePeople(input: String): BigDecimal? =
    input.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** What each person pays, rounded up to the next cent, or null when the amount or the people are not valid. */
fun shareOf(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    val count = parsePeople(people) ?: return null
    return total.divide(count, 2, RoundingMode.CEILING)
}
