package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val DIGITS = Regex("[0-9]+")

/** The number of people written in [text], or null unless it is an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(DIGITS::matches)?.toBigDecimal()?.takeIf { it.signum() > 0 }

/** What each person pays, rounded up to the next cent, so that the bill is always covered. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** The text to show for what is typed in the two fields. */
fun splitResult(amount: String, people: String): String {
    val parsedAmount = parseAmount(amount) ?: return "Invalid"
    val parsedPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays ${formatAmount(share(parsedAmount, parsedPeople))}"
}
