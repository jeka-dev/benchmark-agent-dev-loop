package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

// Not \d: on Android it also matches the digits of other scripts.
private val PEOPLE = Regex("[0-9]+")

/** Returns null unless [text] is an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(PEOPLE::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/**
 * Returns what each person pays, rounded up to the next cent, or null when the amount or the number
 * of people is not valid.
 */
fun split(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    val count = parsePeople(people) ?: return null
    return total.divide(count, 2, RoundingMode.CEILING)
}
