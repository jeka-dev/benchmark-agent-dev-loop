package com.example.split

import com.example.core.parseAmount
import java.io.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/** Without any text, so that it can be shown in another language later. Serializable to outlive the activity. */
sealed interface SplitResult : Serializable {
    data class Share(val amount: BigDecimal) : SplitResult
    data object Invalid : SplitResult {
        private fun readResolve(): Any = Invalid
    }
}

private val INTEGER = Regex("[0-9]+")

/** Returns null when [text] is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    text.takeIf(INTEGER::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Rounded up to the next cent, so that the bill is always covered. */
fun share(amount: BigDecimal, people: BigDecimal): BigDecimal = amount.divide(people, 2, RoundingMode.CEILING)

/** What each person pays, for what is typed in the two fields. */
fun split(amount: String, people: String): SplitResult {
    val validAmount = parseAmount(amount) ?: return SplitResult.Invalid
    val validPeople = parsePeople(people) ?: return SplitResult.Invalid
    return SplitResult.Share(share(validAmount, validPeople))
}
