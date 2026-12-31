package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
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
        assertEquals(BigDecimal("99999999999999999999.99"), parseAmount("99999999999999999999.99"))
    }

    @Test
    fun `rejects other amounts`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "1.2.3", "12,50",
            "1e3", "1 000", " 12", "12\n", "abc", "NaN", "0x10", "١٢",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `keeps the label without leading and trailing spaces`() {
        assertEquals(ExpenseInput("Fresh bread", BigDecimal("2.30")), parseExpense("  Fresh bread ", "2.3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense("   ", "12"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", "12.345"))
    }

    @Test
    fun `formats with two decimals whatever the locale`() {
        val locale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
            assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
            assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(totalOf(emptyList())))
        assertEquals("0.30 €", formatAmount(totalOf(expenses("0.10", "0.20"))))
        assertEquals("100.00 €", formatAmount(totalOf(List(10_000) { expense("0.01") })))
        assertEquals("100000000000000000000.00 €", formatAmount(totalOf(expenses("99999999999999999999.99", "0.01"))))
    }

    private fun expenses(vararg amounts: String) = amounts.map(::expense)

    private fun expense(amount: String) = Expense(label = "x", amount = parseAmount(amount)!!)
}
