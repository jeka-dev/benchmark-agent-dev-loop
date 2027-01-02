package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val PEOPLE_FORMAT = Regex("[0-9]+")

/**
 * Returns what each person pays, rounded up to the next cent, or `null` if the amount is not valid, or if the number
 * of people is not an integer above zero.
 */
fun splitBill(amount: String, people: String): BigDecimal? {
    val parsedAmount = parseAmount(amount) ?: return null
    val parsedPeople = parsePeople(people) ?: return null
    return parsedAmount.divide(parsedPeople, 2, RoundingMode.CEILING)
}

private fun parsePeople(text: String): BigDecimal? =
    text.takeIf(PEOPLE_FORMAT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }
