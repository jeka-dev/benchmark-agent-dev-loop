package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class SplitRulesTest {
    @Test
    fun roundsUpToTheNextCent() {
        assertEquals(BigDecimal("3.34"), share("10", "3"))
        assertEquals(BigDecimal("6.67"), share("20", "3"))
        assertEquals(BigDecimal("0.01"), share("0.01", "1000"))
        assertEquals(BigDecimal("0.01"), share("0.01", "99999999999999999999"))
    }

    @Test
    fun keepsAnExactShare() {
        assertEquals(BigDecimal("2.50"), share("10", "4"))
        assertEquals(BigDecimal("0.10"), share("0.3", "3"))
        assertEquals(BigDecimal("12.50"), share("12.5", "1"))
        assertEquals(BigDecimal("12.50"), share("12,5", "1"))
    }

    @Test
    fun rejectsAnInvalidAmount() {
        listOf("", "0", "-1", "1.234", "1,234", "abc").forEach {
            assertNull("'$it'", share(it, "2"))
        }
    }

    @Test
    fun rejectsAnInvalidNumberOfPeople() {
        listOf("", " ", "0", "00", "-2", "+2", "2.5", "2,5", "2.0", "1e2", "two", "٢").forEach {
            assertNull("'$it'", share("10", it))
        }
    }
}
