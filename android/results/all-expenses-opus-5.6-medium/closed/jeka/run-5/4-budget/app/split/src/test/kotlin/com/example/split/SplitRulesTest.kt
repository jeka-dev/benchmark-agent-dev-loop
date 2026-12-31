package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    private fun eachPays(share: String) = SplitResult.EachPays(BigDecimal(share))

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(eachPays("3.34"), splitBill("10", "3"))
        assertEquals(eachPays("1.67"), splitBill("10", "6"))
        assertEquals(eachPays("1.43"), splitBill("10", "7"))
        assertEquals(eachPays("0.01"), splitBill("0.01", "1000"))
        assertEquals(eachPays("0.01"), splitBill("0.01", "99999999999999999999"))
    }

    @Test
    fun `keeps an exact share as it is`() {
        assertEquals(eachPays("2.50"), splitBill("10", "4"))
        assertEquals(eachPays("12.50"), splitBill("12.5", "1"))
        assertEquals(eachPays("12.50"), splitBill("12,5", "1"))
        assertEquals(eachPays("0.10"), splitBill("0.30", "03"))
        assertEquals(eachPays("33333333333333333333.33"), splitBill("99999999999999999999.99", "3"))
    }

    @Test
    fun `is invalid when the amount is not valid`() {
        listOf("", "0", "-10", "10.001", "10,555", "ten").forEach { assertEquals(it, SplitResult.Invalid, splitBill(it, "3")) }
    }

    @Test
    fun `is invalid when the number of people is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "+3", "2.5", "3.0", "1e1", "three", "٣").forEach {
            assertNull(it, parsePeople(it))
            assertEquals(it, SplitResult.Invalid, splitBill("10", it))
        }
    }
}
