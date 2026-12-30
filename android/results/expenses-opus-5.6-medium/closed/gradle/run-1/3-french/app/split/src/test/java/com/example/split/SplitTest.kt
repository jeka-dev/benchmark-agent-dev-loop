package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {

    @Test
    fun `rounds up to the next cent`() {
        assertShare("3.34", "10", "3")
        assertShare("3.34", "10.01", "3")
        assertShare("3.34", "10.02", "3")
        assertShare("3.35", "10.03", "3")
        assertShare("0.01", "0.01", "1000")
        assertShare("3.35", "10,03", "3")
    }

    @Test
    fun `does not round an exact share`() {
        assertShare("2.50", "10", "4")
        assertShare("12.50", "12.5", "1")
        assertShare("0.01", "0.03", "3")
    }

    @Test
    fun `does not overflow`() {
        assertShare("50000000000000000000000000.01", "100000000000000000000000000.01", "2")
        assertShare("0.01", "10", "100000000000000000000000000")
    }

    @Test
    fun `rejects an amount that is not valid`() {
        for (amount in listOf("", "0", "-10", "1.234", "1,234", "abc")) assertNull("<$amount>", split(amount, "3"))
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        for (people in listOf("", " ", "0", "00", "-3", "2.5", "2,5", "3.0", "1e1", "abc", "٣")) {
            assertNull("<$people>", split("10", people))
        }
    }

    private fun assertShare(expected: String, amount: String, people: String) =
        assertEquals("$amount / $people", expected, split(amount, people)?.toString())
}
