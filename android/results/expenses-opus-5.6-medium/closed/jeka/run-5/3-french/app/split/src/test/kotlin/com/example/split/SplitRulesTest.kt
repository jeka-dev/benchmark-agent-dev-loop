package com.example.split

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitRulesTest {

    @Test
    fun `rounds what each person pays up to the next cent`() {
        listOf(
            Triple("10", "3", "3.34"),
            Triple("10", "4", "2.50"),
            Triple("10.01", "2", "5.01"),
            Triple("12.5", "1", "12.50"),
            Triple("12,5", "1", "12.50"),
            Triple("100", "3", "33.34"),
            Triple("0.01", "3", "0.01"),
            Triple("0.30", "3", "0.10"),
            Triple("10", "03", "3.34"),
            Triple("10", "99999999999999999999", "0.01"),
            Triple("99999999999999999999.99", "1", "99999999999999999999.99"),
        ).forEach { (amount, people, expected) ->
            assertEquals("$amount / $people", BigDecimal(expected), splitBill(amount, people))
        }
    }

    @Test
    fun `is invalid when the amount is not valid`() {
        listOf("", "0", "-1", "12.345", "12,345", "abc").forEach { assertNull("'$it'", splitBill(it, "3")) }
    }

    @Test
    fun `is invalid when the number of people is not an integer above zero`() {
        listOf("", " ", "0", "00", "-3", "+3", "2.5", "2,5", "3.0", "1e1", "abc", "٣")
            .forEach { assertNull("'$it'", splitBill("10", it)) }
    }
}
