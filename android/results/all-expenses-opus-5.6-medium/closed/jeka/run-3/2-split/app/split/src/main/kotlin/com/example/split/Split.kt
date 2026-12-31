package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns null when [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Rounded up to the next cent, so that the bill is always covered. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** The text to show for what is typed in the two fields. */
fun splitResult(amount: String, people: String): String {
    val validAmount = parseAmount(amount) ?: return "Invalid"
    val validPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays ${formatAmount(share(validAmount, validPeople))}"
}
