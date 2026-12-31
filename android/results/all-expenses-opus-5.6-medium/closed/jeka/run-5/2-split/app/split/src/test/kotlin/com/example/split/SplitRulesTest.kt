package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitMessage("10", "3"))
        assertEquals("Each pays 1.67 €", splitMessage("10", "6"))
        assertEquals("Each pays 1.43 €", splitMessage("10", "7"))
        assertEquals("Each pays 0.01 €", splitMessage("0.01", "1000"))
        assertEquals("Each pays 0.01 €", splitMessage("0.01", "99999999999999999999"))
    }

    @Test
    fun `keeps an exact share as it is`() {
        assertEquals("Each pays 2.50 €", splitMessage("10", "4"))
        assertEquals("Each pays 12.50 €", splitMessage("12.5", "1"))
        assertEquals("Each pays 0.10 €", splitMessage("0.30", "03"))
        assertEquals("Each pays 33333333333333333333.33 €", splitMessage("99999999999999999999.99", "3"))
    }

    @Test
    fun `is invalid when the amount is not valid`() {
        listOf("", "0", "-10", "10.001", "10,5", "ten").forEach { assertEquals(it, "Invalid", splitMessage(it, "3")) }
    }

    @Test
    fun `is invalid when the number of people is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "+3", "2.5", "3.0", "1e1", "three", "٣").forEach {
            assertNull(it, parsePeople(it))
            assertEquals(it, "Invalid", splitMessage("10", it))
        }
    }
}
