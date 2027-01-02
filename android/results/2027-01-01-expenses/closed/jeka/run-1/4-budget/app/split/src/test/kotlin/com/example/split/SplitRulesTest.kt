package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun roundsUpToTheNextCent() {
        assertEquals(BigDecimal("3.34"), share("10", "3"))
        assertEquals(BigDecimal("1.67"), share("5", "3"))
        assertEquals(BigDecimal("0.01"), share("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), share("0.01", "99999999999999999999"))
    }

    @Test
    fun exactSharesAreNotRounded() {
        assertEquals(BigDecimal("2.50"), share("10", "4"))
        assertEquals(BigDecimal("12.50"), share("12.5", "1"))
        assertEquals(BigDecimal("12.50"), share("12,5", "1"))
        assertEquals(BigDecimal("0.10"), share("0.30", "3"))
    }

    @Test
    fun refusesAnInvalidAmount() {
        for (amount in listOf("", "0", "-10", "1.234", "1,234", "abc"))
            assertNull("'$amount'", share(amount, "3"))
    }

    @Test
    fun refusesAnInvalidNumberOfPeople() {
        for (people in listOf("", " ", "0", "00", "-3", "+3", "2.5", "3.0", "3,0", "1e3", "abc"))
            assertNull("'$people'", share("10", people))
    }
}
