package com.example.core

import java.util.Locale

private val AMOUNT = Regex("""(\d{1,9})(?:[.,](\d{1,2}))?""")

/** The cents of an amount typed with a point or a comma, or null when it is not a positive one. */
fun centsOf(text: String): Long? {
    val (units, decimals) = AMOUNT.matchEntire(text.trim())?.destructured ?: return null
    return (units.toLong() * 100 + decimals.padEnd(2, '0').toLong()).takeIf { it > 0 }
}

/** As '12.50 €', or '12,50 €' in French. */
fun amountText(cents: Long, locale: Locale): String {
    val separator = if (locale.language == "fr") "," else "."
    return "${cents / 100}$separator${(cents % 100).toString().padStart(2, '0')} €"
}
