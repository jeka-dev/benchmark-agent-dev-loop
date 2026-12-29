package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/** The rules of the application, free of any Android class. Those on amounts are in the core module. */

private val INTEGER = Regex("[0-9]+")

/** The number of people, or null when it is not an integer above zero. */
fun parsePeople(text: String): BigInteger? =
    text.takeIf(INTEGER::matches)?.let(::BigInteger)?.takeIf { it.signum() > 0 }

/** What each person pays, rounded up to the next cent. */
fun share(amount: BigDecimal, people: BigInteger): BigDecimal =
    amount.divide(people.toBigDecimal(), 2, RoundingMode.CEILING)

/** What each person pays for what the user typed, or null when the amount or the number of people is not valid. */
fun splitBill(amount: String, people: String): BigDecimal? {
    val validAmount = parseAmount(amount) ?: return null
    val validPeople = parsePeople(people) ?: return null
    return share(validAmount, validPeople)
}
