package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class SplitTest {

    private fun assertShare(expected: String, amount: String, people: String) =
        assertEquals(BigDecimal(expected), share(amount, people))

    @Test
    fun `rounds up to the next cent`() {
        assertShare("3.34", "10", "3")
        assertShare("1.67", "10", "6")
        assertShare("0.01", "0.01", "1000")
        assertShare("0.01", "0.01", "99999999999999999999")
    }

    @Test
    fun `does not round an exact share`() {
        assertShare("5.00", "10", "2")
        assertShare("12.50", "12.5", "1")
        assertShare("12.50", "12,5", "1")
        assertShare("0.10", "0.30", "3")
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-1", "1.234", "abc").forEach { assertNull("'$it'", share(it, "3")) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "2.5", "3.0", "1e1", "abc").forEach { assertNull("'$it'", share("10", it)) }
    }
}
