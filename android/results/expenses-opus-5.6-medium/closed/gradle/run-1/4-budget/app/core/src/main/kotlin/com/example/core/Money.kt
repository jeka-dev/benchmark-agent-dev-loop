package com.example.core

import java.math.BigDecimal
import java.math.BigInteger

/**
 * An amount of money, as a whole number of cents, so that sums are exact.
 * The number is unbounded: neither an amount nor a total can overflow.
 */
@JvmInline
value class Money(val cents: BigInteger) : Comparable<Money> {

    operator fun plus(other: Money) = Money(cents + other.cents)

    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    /**
     * The amount with two decimals, as `12.50` or `12,50`. The separator is the caller's choice, not the
     * one of the default locale: it has to match the language of the text around the amount.
     */
    fun format(decimalSeparator: String): String = toString().replace(".", decimalSeparator)

    /** The amount with two decimals and a point, whatever the locale. To show it, use [format]. */
    override fun toString(): String = BigDecimal(cents, 2).toPlainString()

    companion object {
        val ZERO = Money(BigInteger.ZERO)

        private val AMOUNT = Regex("""[0-9]+([.,][0-9]{1,2})?""")

        /**
         * Reads `12`, `12.5`, `12.50` or `12,50`: the point and the comma are both accepted, in every language.
         * Returns null unless [text] is a valid, positive amount.
         */
        fun parse(text: String): Money? {
            if (!AMOUNT.matches(text)) return null
            val cents = BigDecimal(text.replace(',', '.')).movePointRight(2).toBigIntegerExact()
            return if (cents.signum() > 0) Money(cents) else null
        }
    }
}

fun Iterable<Money>.sum(): Money = fold(Money.ZERO, Money::plus)
