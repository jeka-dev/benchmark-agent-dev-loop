package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {
    @Test
    fun roundsUpToTheNextCent() {
        assertEquals("Each pays 3.34 €", splitResult("10", "3"))
        assertEquals("Each pays 6.67 €", splitResult("20", "3"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "1000"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "99999999999999999999"))
    }

    @Test
    fun keepsAnExactShare() {
        assertEquals("Each pays 2.50 €", splitResult("10", "4"))
        assertEquals("Each pays 0.10 €", splitResult("0.3", "3"))
        assertEquals("Each pays 12.50 €", splitResult("12.5", "1"))
    }

    @Test
    fun rejectsAnInvalidAmount() {
        listOf("", "0", "-1", "1.234", "12,50", "abc").forEach {
            assertEquals("'$it'", "Invalid", splitResult(it, "2"))
        }
    }

    @Test
    fun rejectsAnInvalidNumberOfPeople() {
        listOf("", " ", "0", "00", "-2", "+2", "2.5", "2.0", "1e2", "two", "٢").forEach {
            assertEquals("'$it'", "Invalid", splitResult("10", it))
        }
    }
}
