package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExpenseTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12"), parseAmount("12"))
        assertEquals(BigDecimal("12.5"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.345", "12.", ".5", ".", "1.2.3", "12,5", "1e3", "1 000", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(Expense("Rye bread", BigDecimal("3")), parseExpense("  Rye bread ", "3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "3"))
        assertNull(parseExpense(" \t ", "3"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `formats amounts with two decimals`() {
        assertEquals("12.00 €", formatAmount(BigDecimal("12")))
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
        assertEquals("12345678901234567890.12 €", formatAmount(BigDecimal("12345678901234567890.12")))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(emptyList<Expense>().total()))
        assertEquals("100.10 €", formatAmount(List(1001) { Expense("x", BigDecimal("0.10")) }.total()))
        assertEquals(
            "90071992547409.94 €",
            formatAmount(listOf("90071992547409.93", "0.01").map { Expense("x", BigDecimal(it)) }.total()),
        )
    }
}
