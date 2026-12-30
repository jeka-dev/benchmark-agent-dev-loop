package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "123456789012345678901234567890.12" to "123456789012345678901234567890.12",
        ).forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.505", "12.500", "12,50", "1 000", " 12", "12\n",
            "1e3", "0x10", "1.2.3", "abc", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("2.30")), parseExpense("  Rye bread ", "2.3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense(" \t ", "12"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `formats with two decimals in any locale`() {
        val locale = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
                assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `total is exact to the cent`() {
        fun expenses(vararg amounts: String) = amounts.map { Expense(label = "x", amount = BigDecimal(it)) }

        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("20.30 €", formatAmount(total(expenses("12.50", "7.80"))))
        assertEquals("100.00 €", formatAmount(total(expenses(*Array(1000) { "0.10" }))))
        assertEquals("90071992547409.94 €", formatAmount(total(expenses("90071992547409.93", "0.01"))))
    }
}
