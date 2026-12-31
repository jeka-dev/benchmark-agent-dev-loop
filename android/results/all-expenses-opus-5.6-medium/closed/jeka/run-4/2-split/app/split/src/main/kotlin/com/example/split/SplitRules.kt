package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

// Not \d, which also matches non-ASCII digits on Android.
private val PEOPLE_PATTERN = Regex("[0-9]+")

/** Returns the number of people, or null if [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(PEOPLE_PATTERN::matches)
        ?.let(::BigDecimal)
        ?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent, or null if the amount or the people are not valid. */
fun splitBill(amount: String, people: String): BigDecimal? {
    val validAmount = parseAmount(amount) ?: return null
    val validPeople = parsePeople(people) ?: return null
    return validAmount.divide(validPeople, 2, RoundingMode.CEILING)
}
