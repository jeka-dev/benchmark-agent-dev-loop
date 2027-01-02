package com.example.split

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** Returns null when the text is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    if (INTEGER.matches(text)) BigDecimal(text).takeIf { it.signum() > 0 } else null

/** What each person pays, rounded up to the next cent. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** The text to show for what the user typed. */
fun splitBill(amount: String, people: String): String {
    val parsedAmount = parseAmount(amount)
    val parsedPeople = parsePeople(people)
    return if (parsedAmount == null || parsedPeople == null) "Invalid"
    else "Each pays " + formatAmount(share(parsedAmount, parsedPeople))
}
