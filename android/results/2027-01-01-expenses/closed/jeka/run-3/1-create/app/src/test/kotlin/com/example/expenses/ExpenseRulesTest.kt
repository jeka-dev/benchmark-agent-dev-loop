package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        val expected = mapOf(
            "12" to "12.00 €", "12.5" to "12.50 €", "12.50" to "12.50 €", "0.01" to "0.01 €",
            "99999999999999999999.99" to "99999999999999999999.99 €",
        )
        expected.forEach { (text, shown) -> assertEquals(shown, formatAmount(parseAmount(text)!!)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.", ".5", "12,5", "1e3", "1.2.3", "abc", "12 €", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(ExpenseInput("Rye bread", BigDecimal("3.2")), parseExpense("  Rye bread ", "3.2"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("20.30 €", formatAmount(total(listOf("12.50", "7.8").map(::BigDecimal))))
        assertEquals("100.00 €", formatAmount(total(List(1000) { BigDecimal("0.1") })))
        assertEquals(
            "90071992547409.94 €",
            formatAmount(total(listOf("90071992547409.93", "0.01").map(::BigDecimal))),
        )
    }
}
