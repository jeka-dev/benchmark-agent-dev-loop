package com.example.split

import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** The number of people, or null if [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** What each one pays, rounded up to the next cent: the bill is always covered. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** What each one pays for what the user typed, or null if the amount or the number of people is not valid. */
fun splitBill(amount: String, people: String): BigDecimal? =
    share(parseAmount(amount) ?: return null, parsePeople(people) ?: return null)
