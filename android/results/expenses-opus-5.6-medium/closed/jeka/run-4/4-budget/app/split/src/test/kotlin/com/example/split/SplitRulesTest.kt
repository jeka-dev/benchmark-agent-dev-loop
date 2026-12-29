package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class SplitRulesTest {

    @Test
    fun shareIsRoundedUpToTheNextCent() {
        assertShare("3.34", "10", "3")
        assertShare("3.34", "10.01", "3")
        assertShare("3.34", "10,01", "3")
        assertShare("0.01", "0.01", "1000")
        assertShare("0.01", "0.01", "99999999999999999999")
    }

    @Test
    fun exactShareIsNotRounded() {
        assertShare("2.50", "10", "4")
        assertShare("12.50", "12.5", "1")
        assertShare("0.10", "0.30", "3")
    }

    @Test
    fun invalidAmount() {
        listOf("", "0", "-1", "1.234", "1,234", "abc").forEach { assertNull("'$it'", shareOf(it, "3")) }
    }

    @Test
    fun invalidPeople() {
        listOf("", " ", "0", "00", "-1", "+2", "2.5", "3.0", "1e1", "abc", "٣")
            .forEach { assertNull("'$it'", shareOf("10", it)) }
    }

    private fun assertShare(expected: String, amount: String, people: String) =
        assertEquals(BigDecimal(expected), shareOf(amount, people))
}
