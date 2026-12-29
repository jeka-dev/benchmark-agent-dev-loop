package com.example.split

import com.example.core.parseAmount
import java.io.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

private val DIGITS = Regex("[0-9]+")

/** The number of people written in [text], or null unless it is an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(DIGITS::matches)?.toBigDecimal()?.takeIf { it.signum() > 0 }

/** What each person pays, or null when what was typed is not valid. It holds no text, as the language may change. */
data class SplitResult(val share: BigDecimal?) : Serializable

/** Splits what is typed in the two fields, rounding up to the next cent, so that the bill is always covered. */
fun split(amount: String, people: String): SplitResult {
    val parsedAmount = parseAmount(amount) ?: return SplitResult(null)
    val parsedPeople = parsePeople(people) ?: return SplitResult(null)
    return SplitResult(parsedAmount.divide(parsedPeople, 2, RoundingMode.CEILING))
}
