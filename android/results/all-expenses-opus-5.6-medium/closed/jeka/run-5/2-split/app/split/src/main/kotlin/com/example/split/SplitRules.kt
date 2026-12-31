package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns the number of people, or null when [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Returns what each person pays, rounded up to the next cent. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** Returns the message to show for what the user typed. */
fun splitMessage(amount: String, people: String): String {
    val validAmount = parseAmount(amount) ?: return "Invalid"
    val validPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays ${formatAmount(share(validAmount, validPeople))}"
}
