package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val PEOPLE_PATTERN = Regex("[0-9]+")

/** Returns the number of people written in [text], or null if it is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(PEOPLE_PATTERN::matches)
        ?.let(::BigDecimal)
        ?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent, or null if one of the fields is not valid. */
fun shareOf(amount: String, people: String): BigDecimal? {
    val parsedAmount = parseAmount(amount) ?: return null
    val parsedPeople = parsePeople(people) ?: return null
    return parsedAmount.divide(parsedPeople, 2, RoundingMode.CEILING)
}
