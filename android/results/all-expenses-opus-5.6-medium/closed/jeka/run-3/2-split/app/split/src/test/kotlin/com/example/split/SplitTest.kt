package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitResult("10", "3"))
        assertEquals("Each pays 1.67 €", splitResult("5", "3"))
        assertEquals("Each pays 0.01 €", splitResult("0.01", "100"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals("Each pays 2.50 €", splitResult("10", "4"))
        assertEquals("Each pays 0.10 €", splitResult("0.3", "3"))
        assertEquals("Each pays 12.50 €", splitResult("12.50", "1"))
    }

    @Test
    fun `accepts numbers of any size`() {
        assertEquals("Each pays 0.01 €", splitResult("10", "99999999999999999999"))
        assertEquals("Each pays 33333333333333333333.34 €", splitResult("100000000000000000000", "3"))
    }

    @Test
    fun `refuses an invalid amount`() {
        listOf("", "0", "-10", "10.123", "abc").forEach { assertEquals(it, "Invalid", splitResult(it, "3")) }
    }

    @Test
    fun `refuses a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "2.5", "3.0", "1e1", "abc").forEach {
            assertEquals(it, "Invalid", splitResult("10", it))
        }
    }
}
