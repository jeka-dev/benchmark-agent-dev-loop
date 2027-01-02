package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns the number of people typed by the user, or null if it is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent, or null if the input is not valid. */
fun share(amount: String, people: String): BigDecimal? {
    val total = parseAmount(amount) ?: return null
    return total.divide(parsePeople(people) ?: return null, 2, RoundingMode.CEILING)
}
