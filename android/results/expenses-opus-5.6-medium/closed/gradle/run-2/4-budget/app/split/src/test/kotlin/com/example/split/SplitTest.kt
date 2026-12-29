package com.example.split

import com.example.core.formatAmount
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {

    private fun assertSplit(expected: String, amount: String, people: String) =
        assertEquals("$amount / $people", expected, formatAmount(split(amount, people)!!, Locale.ENGLISH))

    @Test
    fun `rounds up to the next cent`() {
        assertSplit("3.34 €", "10", "3")
        assertSplit("3.34 €", "10,00", "3")
        assertSplit("5.26 €", "10,51", "2")
        assertSplit("0.01 €", "0.01", "2")
        assertSplit("0.01 €", "0.01", "1000000")
        // 1.00001: far below half a cent.
        assertSplit("1.01 €", "1000.01", "1000")
    }

    @Test
    fun `does not round an exact share`() {
        assertSplit("12.50 €", "12.5", "1")
        assertSplit("3.00 €", "9", "3")
        assertSplit("0.10 €", "0.30", "3")
        assertSplit("1.10 €", "3.30", "03")
    }

    @Test
    fun `has no upper limit`() {
        assertSplit("50000000000000000000.01 €", "100000000000000000000.01", "2")
        assertSplit("0.01 €", "10", "99999999999999999999")
    }

    @Test
    fun `refuses an invalid amount`() {
        for (amount in listOf("", "0", "-10", "10.001", "10,555", "ten")) {
            assertNull("<$amount>", split(amount, "3"))
        }
    }

    @Test
    fun `refuses a number of people which is not an integer above zero`() {
        for (people in listOf("", " ", "0", "00", "-3", "+3", "2.5", "2,5", "3.0", "3 ", "1e2", "two", "٣")) {
            assertNull("<$people>", split("10", people))
        }
    }
}
