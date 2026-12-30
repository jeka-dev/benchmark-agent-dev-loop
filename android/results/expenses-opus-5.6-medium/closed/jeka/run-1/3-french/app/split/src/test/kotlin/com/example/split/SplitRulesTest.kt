package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `share is rounded up to the next cent`() {
        assertEquals(BigDecimal("3.34"), splitBill("10", "3"))
        assertEquals(BigDecimal("1.43"), splitBill("10", "7")) // 1.4285...
        assertEquals(BigDecimal("3.34"), splitBill("10.01", "3")) // 3.3366...
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "1000"))
    }

    @Test
    fun `exact share is not rounded`() {
        assertEquals(BigDecimal("2.50"), splitBill("10", "4"))
        assertEquals(BigDecimal("0.10"), splitBill("0.30", "3"))
        assertEquals(BigDecimal("12.50"), splitBill("12.5", "1"))
        assertEquals(BigDecimal("12.50"), splitBill("12,5", "1"))
    }

    @Test
    fun `there is no upper limit`() {
        assertEquals(BigDecimal("50000000000000000000.01"), splitBill("100000000000000000000.01", "2"))
        assertEquals(BigDecimal("0.01"), splitBill("10", "99999999999999999999"))
    }

    @Test
    fun `amount must be valid`() {
        listOf("", "0", "-10", "1.234", "1,234", "abc").forEach { assertNull(it, splitBill(it, "3")) }
    }

    @Test
    fun `people must be an integer above zero`() {
        listOf("", " ", "0", "-3", "2.5", "2,5", "3.0", "1e2", "abc", "٣")
            .forEach { assertNull(it, splitBill("10", it)) }
    }
}
