package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `share is rounded up to the next cent`() {
        assertEquals("Each pays 3.34 €", splitBill("10", "3"))
        assertEquals("Each pays 1.43 €", splitBill("10", "7")) // 1.4285...
        assertEquals("Each pays 3.34 €", splitBill("10.01", "3")) // 3.3366...
        assertEquals("Each pays 0.01 €", splitBill("0.01", "1000"))
    }

    @Test
    fun `exact share is not rounded`() {
        assertEquals("Each pays 2.50 €", splitBill("10", "4"))
        assertEquals("Each pays 0.10 €", splitBill("0.30", "3"))
        assertEquals("Each pays 12.50 €", splitBill("12.5", "1"))
    }

    @Test
    fun `there is no upper limit`() {
        assertEquals("Each pays 50000000000000000000.01 €", splitBill("100000000000000000000.01", "2"))
        assertEquals("Each pays 0.01 €", splitBill("10", "99999999999999999999"))
    }

    @Test
    fun `amount must be valid`() {
        listOf("", "0", "-10", "1.234", "12,5", "abc").forEach { assertEquals(it, "Invalid", splitBill(it, "3")) }
    }

    @Test
    fun `people must be an integer above zero`() {
        listOf("", " ", "0", "-3", "2.5", "3.0", "1e2", "abc", "٣")
            .forEach { assertEquals(it, "Invalid", splitBill("10", it)) }
    }
}
