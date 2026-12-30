package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {

    private fun assertSplit(expected: String, amount: String, people: String) =
        assertEquals(BigDecimal(expected), splitBill(amount, people))

    @Test
    fun `each share is rounded up to the next cent`() {
        assertSplit("3.34", "10", "3")
        assertSplit("1.67", "10", "6")
        assertSplit("0.01", "0.01", "1000")
        assertSplit("33333333333333333333.34", "100000000000000000000", "3")
        assertSplit("0.01", "1", "99999999999999999999")
    }

    @Test
    fun `an exact share is not rounded`() {
        assertSplit("2.50", "10", "4")
        assertSplit("12.50", "12.5", "1")
        assertSplit("6.25", "12,5", "2")
        assertSplit("0.10", "0.30", "3")
    }

    @Test
    fun `the amount must be valid`() {
        for (amount in listOf("", "0", "-10", "10.005", "abc")) {
            assertNull("<$amount>", splitBill(amount, "3"))
        }
    }

    @Test
    fun `the number of people must be an integer above zero`() {
        for (people in listOf("", " ", "0", "00", "-3", "2.5", "3.0", "1e2", "abc", "٣")) {
            assertNull("<$people>", splitBill("10", people))
        }
    }
}
