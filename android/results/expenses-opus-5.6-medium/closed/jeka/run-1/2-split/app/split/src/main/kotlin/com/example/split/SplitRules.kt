package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

// ASCII digits only: on Android, \d also matches the digits of other scripts.
private val INTEGER = Regex("[0-9]+")

/** Parses an integer above zero. Returns `null` for anything else. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)
        ?.let(::BigDecimal)
        ?.takeIf { it.signum() > 0 }

/** What each person pays, rounded up to the next cent: together they never pay less than [amount]. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal =
    amount.divide(people, 2, RoundingMode.CEILING)

/** The text to show for what the user typed. */
fun splitBill(amount: String, people: String): String {
    val parsedAmount = parseAmount(amount) ?: return "Invalid"
    val parsedPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays ${formatAmount(share(parsedAmount, parsedPeople))}"
}
