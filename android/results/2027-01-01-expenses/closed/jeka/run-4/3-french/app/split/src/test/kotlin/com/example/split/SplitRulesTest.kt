package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(BigDecimal("3.34"), splitBill("10", "3").share)
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "1000").share)
        assertEquals(BigDecimal("33.34"), splitBill("100.01", "3").share)
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals(BigDecimal("2.50"), splitBill("10", "4").share)
        assertEquals(BigDecimal("12.50"), splitBill("12.5", "1").share)
        assertEquals(BigDecimal("0.10"), splitBill("0.30", "3").share)
    }

    @Test
    fun `accepts any size`() {
        assertEquals(BigDecimal("0.01"), splitBill("1", "99999999999999999999").share)
        assertEquals(BigDecimal("50000000000000000000.00"), splitBill("99999999999999999999.99", "2").share)
    }

    @Test
    fun `accepts a comma`() {
        assertEquals(BigDecimal("4.17"), splitBill("12,5", "3").share)
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-10", "10.001", "abc").forEach { assertNull("amount '$it'", splitBill(it, "3").share) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "-1", "2.5", "3.0", "1e1", "two").forEach {
            assertNull("people '$it'", splitBill("10", it).share)
        }
    }
}
