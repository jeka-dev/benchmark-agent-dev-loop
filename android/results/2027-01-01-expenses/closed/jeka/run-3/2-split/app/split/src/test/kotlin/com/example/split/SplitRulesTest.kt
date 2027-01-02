package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitBill("10", "3"))
        assertEquals("Each pays 6.67 €", splitBill("20", "3"))
        assertEquals("Each pays 0.01 €", splitBill("0.01", "1000"))
        assertEquals("Each pays 0.01 €", splitBill("0.01", "99999999999999999999"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals("Each pays 2.50 €", splitBill("10", "4"))
        assertEquals("Each pays 12.50 €", splitBill("12.5", "1"))
        assertEquals("Each pays 0.10 €", splitBill("0.3", "3"))
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-10", "1.234", "1,5", "abc").forEach { assertEquals("'$it'", "Invalid", splitBill(it, "3")) }
    }

    @Test
    fun `rejects a number of people which is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "2.5", "3.0", "1e1", "abc", "٣").forEach {
            assertEquals("'$it'", "Invalid", splitBill("10", it))
        }
    }
}
