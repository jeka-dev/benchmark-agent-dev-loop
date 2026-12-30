package com.example.expenses

import java.math.BigDecimal
import java.math.BigInteger

/**
 * An amount of money, as a whole number of cents, so that sums are exact.
 * The number is unbounded: neither an amount nor a total can overflow.
 */
@JvmInline
value class Money(val cents: BigInteger) {

    operator fun plus(other: Money) = Money(cents + other.cents)

    /** The amount with two decimals and a point, whatever the locale, as `12.50`. */
    override fun toString(): String = BigDecimal(cents, 2).toPlainString()

    companion object {
        val ZERO = Money(BigInteger.ZERO)

        private val AMOUNT = Regex("""[0-9]+(\.[0-9]{1,2})?""")

        /** Reads `12`, `12.5` or `12.50`. Returns null unless [text] is a valid, positive amount. */
        fun parse(text: String): Money? {
            if (!AMOUNT.matches(text)) return null
            val cents = BigDecimal(text).movePointRight(2).toBigIntegerExact()
            return if (cents.signum() > 0) Money(cents) else null
        }
    }
}

fun Iterable<Money>.sum(): Money = fold(Money.ZERO, Money::plus)
