package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns null if [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/**
 * What each person pays, rounded up to the next cent: together, they never pay less than the amount.
 * Returns null if the amount or the number of people, as typed, is not valid.
 */
fun share(amount: String, people: String): BigDecimal? {
    val parsedAmount = parseAmount(amount) ?: return null
    val parsedPeople = parsePeople(people) ?: return null
    return parsedAmount.divide(parsedPeople, 2, RoundingMode.CEILING)
}
