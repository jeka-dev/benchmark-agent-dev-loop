package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns null if [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** What each person pays, rounded up to the next cent: together, they never pay less than [amount]. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal =
    amount.divide(people, 2, RoundingMode.CEILING)

/** The text to show for the amount and the number of people, as typed. */
fun splitResult(amount: String, people: String): String {
    val parsedAmount = parseAmount(amount) ?: return "Invalid"
    val parsedPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays " + formatAmount(share(parsedAmount, parsedPeople))
}
