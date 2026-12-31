package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val PEOPLE_FORMAT = Regex("[0-9]+")

/** Returns the number of people written in [text], an integer above zero, or `null` if it is not valid. */
fun parsePeople(text: String): BigDecimal? {
    if (!PEOPLE_FORMAT.matches(text)) return null
    return BigDecimal(text).takeIf { it.signum() > 0 }
}

/** What each person pays, rounded up to the next cent so that the bill is always covered. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.UP)

/** The text to show for the two fields, as typed. */
fun splitResult(amount: String, people: String): String {
    val parsedAmount = parseAmount(amount) ?: return "Invalid"
    val parsedPeople = parsePeople(people) ?: return "Invalid"
    return "Each pays ${formatAmount(share(parsedAmount, parsedPeople))}"
}
