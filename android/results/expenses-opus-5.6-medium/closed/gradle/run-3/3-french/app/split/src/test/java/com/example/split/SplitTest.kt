package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {
    private fun assertShare(expected: String, amount: String, people: String) =
        assertEquals("$amount / $people", BigDecimal(expected), splitBill(amount, people))

    @Test
    fun `rounds up to the next cent`() {
        assertShare("3.34", "10", "3")
        assertShare("1.67", "10", "6")
        assertShare("0.01", "0.01", "3")
        assertShare("0.01", "0.01", "99999999999999999999")
        assertShare("33333333333333333333.34", "100000000000000000000", "3")
    }

    @Test
    fun `does not round an exact share`() {
        assertShare("2.50", "10", "4")
        assertShare("12.50", "12.5", "1")
        assertShare("12.50", "12,5", "1")
        assertShare("0.10", "0.30", "3")
    }

    @Test
    fun `rejects an amount that is not valid`() {
        listOf("", "0", "-1", "12.345", "12,345", "abc").forEach { assertNull("<$it>", splitBill(it, "3")) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "1.5", "1,5", "2.0", "1e3", "abc", "٣").forEach {
            assertNull("<$it>", splitBill("10", it))
        }
    }
}
