package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val PEOPLE_FORMAT = Regex("[0-9]+")

/** Returns the number of people written in [text], an integer above zero, or `null` if it is not valid. */
fun parsePeople(text: String): BigDecimal? {
    if (!PEOPLE_FORMAT.matches(text)) return null
    return BigDecimal(text).takeIf { it.signum() > 0 }
}

/**
 * Returns what each person pays for the two fields, as typed, or `null` if one of them is not valid.
 * It is rounded up to the next cent, so that the bill is always covered.
 */
fun share(amount: String, people: String): BigDecimal? {
    val parsedAmount = parseAmount(amount) ?: return null
    val parsedPeople = parsePeople(people) ?: return null
    return parsedAmount.divide(parsedPeople, 2, RoundingMode.UP)
}
