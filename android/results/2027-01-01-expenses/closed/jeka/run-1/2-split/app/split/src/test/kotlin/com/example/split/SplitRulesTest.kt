package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {

    @Test
    fun roundsUpToTheNextCent() {
        assertEquals("Each pays 3.34 €", splitResult("10", "3"))
        assertEquals("Each pays 1.67 €", splitResult("5", "3"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "1000"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "99999999999999999999"))
    }

    @Test
    fun exactSharesAreNotRounded() {
        assertEquals("Each pays 2.50 €", splitResult("10", "4"))
        assertEquals("Each pays 12.50 €", splitResult("12.5", "1"))
        assertEquals("Each pays 0.10 €", splitResult("0.30", "3"))
    }

    @Test
    fun refusesAnInvalidAmount() {
        for (amount in listOf("", "0", "-10", "1.234", "12,5", "abc"))
            assertEquals("'$amount'", "Invalid", splitResult(amount, "3"))
    }

    @Test
    fun refusesAnInvalidNumberOfPeople() {
        for (people in listOf("", " ", "0", "00", "-3", "+3", "2.5", "3.0", "1e3", "abc"))
            assertEquals("'$people'", "Invalid", splitResult("10", people))
    }
}
