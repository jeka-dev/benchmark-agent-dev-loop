package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(BigDecimal("3.34"), splitBill("10", "3"))
        assertEquals(BigDecimal("1.43"), splitBill("10", "7"))
        assertEquals(BigDecimal("4.17"), splitBill("12,5", "3"))
        assertEquals(BigDecimal("33.34"), splitBill("100.01", "3"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "99999999999999999999"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals(BigDecimal("5.00"), splitBill("10", "2"))
        assertEquals(BigDecimal("0.10"), splitBill("0.3", "3"))
        assertEquals(BigDecimal("12.50"), splitBill("12.50", "1"))
        assertEquals(BigDecimal("12.50"), splitBill("25", "02"))
    }

    @Test
    fun `rejects a number of people which is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "+3", "2.5", "3.0", "3 ", "1e1", "abc", "٣")
            .forEach { assertNull("'$it'", splitBill("10", it)) }
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-10", "10.001", "10,555", "abc").forEach { assertNull("'$it'", splitBill(it, "3")) }
    }
}
