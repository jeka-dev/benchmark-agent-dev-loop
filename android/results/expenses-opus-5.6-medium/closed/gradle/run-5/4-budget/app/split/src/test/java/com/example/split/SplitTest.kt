package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitTest {
    private fun assertPays(expected: String, amount: String, people: String) =
        assertEquals("$amount / $people", SplitResult(BigDecimal(expected)), split(amount, people))

    @Test
    fun `rounds up to the next cent`() {
        assertPays("3.34", "10", "3")
        assertPays("1.67", "10", "6")
        assertPays("0.01", "0.01", "7")
        assertPays("33333333333333333333.34", "100000000000000000000", "3")
        assertPays("0.01", "1", "99999999999999999999")
    }

    @Test
    fun `keeps an exact share as it is`() {
        assertPays("2.50", "10", "4")
        assertPays("12.50", "12.5", "1")
        assertPays("12.50", "12,5", "1")
        assertPays("0.10", "0.30", "3")
        assertPays("1.10", "3.30", "03")
    }

    @Test
    fun `rejects an amount that is not valid`() {
        listOf("", "0", "-10", "1.234", "1,234", "ten").forEach {
            assertEquals("<$it>", SplitResult(null), split(it, "3"))
        }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "+3", "2.5", "3.0", "1e2", "three", "٣").forEach {
            assertEquals("<$it>", SplitResult(null), split("10", it))
        }
    }
}
