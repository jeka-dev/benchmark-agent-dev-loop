package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(BigDecimal("3.34"), splitBill("10", "3"))
        assertEquals(BigDecimal("1.67"), splitBill("5", "3"))
        assertEquals(BigDecimal("3.50"), splitBill("10,5", "3"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "99999999999999999999"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals(BigDecimal("2.50"), splitBill("10", "4"))
        assertEquals(BigDecimal("12.50"), splitBill("12.5", "1"))
        assertEquals(BigDecimal("0.10"), splitBill("0.30", "3"))
    }

    @Test
    fun `rejects people that are not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "+3", "2.5", "3.0", "3 ", "1e1", "abc", "٣").forEach {
            assertNull("'$it' should be rejected", splitBill("10", it))
        }
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-10", "10.001", "10,555", "abc").forEach {
            assertNull("'$it' should be rejected", splitBill(it, "3"))
        }
    }
}
