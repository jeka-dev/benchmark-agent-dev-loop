package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitBill("10", "3"))
        assertEquals("Each pays 0.01 €", splitBill("0.01", "1000"))
        assertEquals("Each pays 33.34 €", splitBill("100.01", "3"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals("Each pays 2.50 €", splitBill("10", "4"))
        assertEquals("Each pays 12.50 €", splitBill("12.5", "1"))
        assertEquals("Each pays 0.10 €", splitBill("0.30", "3"))
    }

    @Test
    fun `accepts any size`() {
        assertEquals("Each pays 0.01 €", splitBill("1", "99999999999999999999"))
        assertEquals("Each pays 50000000000000000000.00 €", splitBill("99999999999999999999.99", "2"))
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-10", "10.001", "abc").forEach { assertEquals("amount '$it'", "Invalid", splitBill(it, "3")) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "-1", "2.5", "3.0", "1e1", "two").forEach {
            assertEquals("people '$it'", "Invalid", splitBill("10", it))
        }
    }
}
