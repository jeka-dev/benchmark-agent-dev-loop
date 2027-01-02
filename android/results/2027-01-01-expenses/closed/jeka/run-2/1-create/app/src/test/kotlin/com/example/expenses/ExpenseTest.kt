package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `rejects any other amount`() {
        val invalid = listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "1.2.3", "12,50",
            "1e3", "0x1", "12 ", "1 2", "12\n", "NaN", "١٢",
        )
        for (text in invalid) assertNull("'$text'", parseAmount(text))
    }

    @Test
    fun `trims the label`() {
        assertEquals(Expense(label = "Rye bread", amount = BigDecimal("3.20")), parseExpense("  Rye bread ", "3.2"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `formats with two decimals and a dot in every locale`() {
        val default = Locale.getDefault()
        try {
            for (locale in listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG"))) {
                Locale.setDefault(locale)
                assertEquals("12.50 €", formatAmount(parseAmount("12.5")!!))
                assertEquals("1234567.00 €", formatAmount(parseAmount("1234567")!!))
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(emptyList<Expense>().total()))
        assertEquals("20.30 €", totalOf("12.50", "7.8"))
        assertEquals("100.00 €", totalOf(*Array(1000) { "0.10" }))
        assertEquals("100000000000000000000.00 €", totalOf("99999999999999999999.99", "0.01"))
    }

    private fun totalOf(vararg amounts: String) =
        formatAmount(amounts.map { parseExpense("x", it)!! }.total())
}
