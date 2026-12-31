package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds up to the next cent`() {
        assertEquals(BigDecimal("3.34"), share("10", "3"))
        assertEquals(BigDecimal("1.67"), share("10", "6"))
        assertEquals(BigDecimal("0.01"), share("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), share("1", "99999999999999999999"))
    }

    @Test
    fun `does not round an exact share`() {
        assertEquals(BigDecimal("2.50"), share("10", "4"))
        assertEquals(BigDecimal("12.50"), share("12.5", "1"))
        assertEquals(BigDecimal("12.50"), share("12,5", "1"))
        assertEquals(BigDecimal("0.10"), share("0.30", "03"))
    }

    @Test
    fun `rejects an invalid amount`() {
        listOf("", "0", "-1", "1.234", "1,234", "abc").forEach { assertNull(it, share(it, "3")) }
    }

    @Test
    fun `rejects a number of people that is not an integer above zero`() {
        listOf("", " ", "0", "00", "-1", "+3", "2.5", "2,5", "3.0", "1e1", "abc", " 3", "٣")
            .forEach { assertNull("'$it'", share("10", it)) }
    }
}
