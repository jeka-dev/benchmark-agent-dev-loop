package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitResult("10", "3"))
        assertEquals("Each pays 1.67 €", splitResult("10", "6"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "1000"))
        assertEquals("Each pays 0.01 €", splitResult("1", "99999999999999999999"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals("Each pays 2.50 €", splitResult("10", "4"))
        assertEquals("Each pays 12.50 €", splitResult("12.5", "1"))
        assertEquals("Each pays 0.10 €", splitResult("0.30", "03"))
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-1", "1.234", "12,5", "abc").forEach { assertEquals(it, "Invalid", splitResult(it, "3")) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "+3", "2.5", "3.0", "1e1", "abc", " 3", "٣")
            .forEach { assertEquals("'$it'", "Invalid", splitResult("10", it)) }
    }
}
