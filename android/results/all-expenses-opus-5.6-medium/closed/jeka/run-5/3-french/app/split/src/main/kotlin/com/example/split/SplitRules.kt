package com.example.split

import com.example.core.parseAmount
import java.io.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/** Holds no text, so that it can be shown in another language. Serializable to be kept when the screen is recreated. */
sealed interface SplitResult : Serializable {
    data class EachPays(val share: BigDecimal) : SplitResult
    data object Invalid : SplitResult
}

private val INTEGER = Regex("[0-9]+")

/** Returns the number of people, or null when [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Splits what the user typed: each person pays the share, rounded up to the next cent. */
fun splitBill(amount: String, people: String): SplitResult {
    val validAmount = parseAmount(amount) ?: return SplitResult.Invalid
    val validPeople = parsePeople(people) ?: return SplitResult.Invalid
    return SplitResult.EachPays(validAmount.divide(validPeople, 2, RoundingMode.CEILING))
}
