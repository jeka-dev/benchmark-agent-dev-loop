package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(BigDecimal("3.34"), splitBill("10", "3"))
        assertEquals(BigDecimal("1.67"), splitBill("5", "3"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), splitBill("0.01", "99999999999999999999"))
    }

    @Test
    fun `keeps an exact share as it is`() {
        assertEquals(BigDecimal("2.50"), splitBill("10", "4"))
        assertEquals(BigDecimal("12.50"), splitBill("12.5", "1"))
        assertEquals(BigDecimal("12.50"), splitBill("12,5", "1"))
        assertEquals(BigDecimal("0.10"), splitBill("0.30", "3"))
    }

    @Test
    fun `rejects an invalid amount`() {
        for (amount in listOf("", "0", "-10", "1.234", "abc")) assertNull("'$amount'", splitBill(amount, "3"))
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        for (people in listOf("", " ", "0", "-1", "2.5", "3.0", "abc", "1e1")) {
            assertNull("'$people'", splitBill("10", people))
        }
    }
}
