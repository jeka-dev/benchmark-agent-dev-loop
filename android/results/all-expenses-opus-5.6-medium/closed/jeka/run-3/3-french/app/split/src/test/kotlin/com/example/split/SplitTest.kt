package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitTest {

    private fun shareOf(amount: String) = SplitResult.Share(BigDecimal(amount))

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(shareOf("3.34"), split("10", "3"))
        assertEquals(shareOf("1.67"), split("5", "3"))
        assertEquals(shareOf("0.01"), split("0.01", "100"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals(shareOf("2.50"), split("10", "4"))
        assertEquals(shareOf("0.10"), split("0.3", "3"))
        assertEquals(shareOf("12.50"), split("12.50", "1"))
    }

    @Test
    fun `accepts a comma in the amount, not in the number of people`() {
        assertEquals(shareOf("4.17"), split("12,5", "3"))
        assertEquals(SplitResult.Invalid, split("12,5", "2,5"))
    }

    @Test
    fun `accepts numbers of any size`() {
        assertEquals(shareOf("0.01"), split("10", "99999999999999999999"))
        assertEquals(shareOf("33333333333333333333.34"), split("100000000000000000000", "3"))
    }

    @Test
    fun `refuses an invalid amount`() {
        listOf("", "0", "-10", "10.123", "abc").forEach { assertEquals(it, SplitResult.Invalid, split(it, "3")) }
    }

    @Test
    fun `refuses a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "2.5", "3.0", "1e1", "abc").forEach {
            assertEquals(it, SplitResult.Invalid, split("10", it))
        }
    }
}
