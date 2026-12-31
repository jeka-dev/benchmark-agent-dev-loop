package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        val expected = mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "99999999999999999999.99" to "99999999999999999999.99",
        )
        expected.forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.345", "12.500", "12,5", "1.2.3",
            "1e3", "abc", "12 €", "1 000", " 12", "12\n", "NaN", "0x10", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(ExpenseInput("Brown bread", BigDecimal("2.50")), parseExpense("  Brown bread \t", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `formats with two decimals`() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
    }

    @Test
    fun `total is exact`() {
        fun expenses(vararg amounts: String) = amounts.map { Expense(label = "x", amount = BigDecimal(it)) }

        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("20.30 €", formatAmount(total(expenses("12.50", "7.80"))))
        assertEquals("100.00 €", formatAmount(total(List(1000) { expenses("0.10").single() })))
        assertEquals(
            "100000000000000000000.00 €",
            formatAmount(total(expenses("99999999999999999999.99", "0.01"))),
        )
    }
}
