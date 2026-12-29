package com.example.split

import com.example.core.Money
import java.math.BigInteger

private val PEOPLE = Regex("[0-9]+")

/**
 * What each person pays, rounded up to the next cent, so that together they always cover the bill.
 * Returns null when [amount] is not valid, or when [people] is not an integer above zero.
 */
fun split(amount: String, people: String): Money? {
    val money = Money.parse(amount) ?: return null
    if (!PEOPLE.matches(people)) return null
    val count = BigInteger(people)
    if (count.signum() == 0) return null
    return Money((money.cents + count - BigInteger.ONE) / count)
}
