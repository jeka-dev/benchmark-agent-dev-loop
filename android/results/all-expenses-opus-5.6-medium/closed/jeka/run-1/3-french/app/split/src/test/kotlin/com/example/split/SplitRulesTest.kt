package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `the share is rounded up to the next cent`() {
        assertEquals(BigDecimal("3.34"), shareOf("10", "3"))
        assertEquals(BigDecimal("3.34"), shareOf("10,01", "3"))
        assertEquals(BigDecimal("1.67"), shareOf("5", "3"))
        assertEquals(BigDecimal("0.01"), shareOf("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), shareOf("0.01", "99999999999999999999"))
    }

    @Test
    fun `an exact share is not rounded`() {
        assertEquals(BigDecimal("2.50"), shareOf("10", "4"))
        assertEquals(BigDecimal("0.10"), shareOf("0.30", "3"))
        assertEquals(BigDecimal("12.50"), shareOf("12.5", "1"))
    }

    @Test
    fun `the number of people is an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "+3", "1.5", "3.0", "3 ", "abc", "1e1").forEach {
            assertNull("'$it' should be rejected", shareOf("10", it))
        }
    }

    @Test
    fun `the amount must be valid`() {
        listOf("", "0", "-10", "10.001", "10,555", "abc").forEach {
            assertNull("'$it' should be rejected", shareOf(it, "3"))
        }
    }
}
