package com.example.split

import com.example.core.parseAmount
import java.io.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

private val INTEGER = Regex("[0-9]+")

/** What each person pays, or null when the input is not valid. Has no text, to be shown in any language. */
data class SplitResult(val share: BigDecimal?) : Serializable

/** Returns null when the text is not an integer above zero. */
fun parsePeople(text: String): BigDecimal? =
    if (INTEGER.matches(text)) BigDecimal(text).takeIf { it.signum() > 0 } else null

/** Splits what the user typed, rounding up to the next cent. */
fun splitBill(amount: String, people: String): SplitResult {
    val parsedAmount = parseAmount(amount)
    val parsedPeople = parsePeople(people)
    return SplitResult(
        if (parsedAmount == null || parsedPeople == null) null
        else parsedAmount.divide(parsedPeople, 2, RoundingMode.CEILING)
    )
}
