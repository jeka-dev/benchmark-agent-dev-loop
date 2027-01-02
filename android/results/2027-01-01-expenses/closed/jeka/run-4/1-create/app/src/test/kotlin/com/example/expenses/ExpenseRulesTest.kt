package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `rejects other amounts`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", "1e3", "12,50", "1 000", "abc", "1.2.3", "NaN",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Brown bread", BigDecimal("2.30")), parseExpense("  Brown bread ", "2.3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact`() {
        assertEquals(BigDecimal("0.00"), total(emptyList()))
        assertEquals(BigDecimal("0.30"), total(listOf(BigDecimal("0.10"), BigDecimal("0.20"))))
        assertEquals(BigDecimal("100.00"), total(List(10_000) { BigDecimal("0.01") }))
        // More than a Long of cents
        val huge = parseAmount("99999999999999999999.99")!!
        assertEquals(BigDecimal("100000000000000000000.00"), total(listOf(huge, BigDecimal("0.01"))))
    }

    @Test
    fun `formats with two decimals and the currency`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
    }
}
