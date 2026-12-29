package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    private fun expenses(vararg amounts: String) =
        amounts.mapIndexed { index, amount -> Expense(index + 1L, "Label", parseAmount(amount)!!) }

    @Test
    fun `accepts a positive number with at most two decimals`() {
        val accepted = mapOf(
            "12" to "12.00",
            "12.5" to "12.50",
            "12.50" to "12.50",
            "0.01" to "0.01",
            "007" to "7.00",
            "123456789012345678901234567890.12" to "123456789012345678901234567890.12",
        )
        for ((text, expected) in accepted) {
            assertEquals(text, BigDecimal(expected), parseAmount(text))
        }
    }

    @Test
    fun `refuses any other amount`() {
        val refused = listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.", ".5", ".", "12.505", "12.500",
            "12,5", "1.2.3", "1e3", "0x10", "12 €", "1 000", " 12", "12\n", "NaN", "١٢",
        )
        for (text in refused) {
            assertNull("<$text>", parseAmount(text))
        }
    }

    @Test
    fun `trims the label`() {
        assertEquals(
            ExpenseInput("Rye  bread", BigDecimal("3.20")),
            parseExpense("  Rye  bread ", "3.2"),
        )
    }

    @Test
    fun `refuses a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "1.234"))
    }

    @Test
    fun `formats with two decimals in every locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(parseAmount("12.5")!!))
                assertEquals("1234567.00 €", formatAmount(parseAmount("1234567")!!))
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `the total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(expenses().total()))
        assertEquals("20.30 €", formatAmount(expenses("12.5", "7.80").total()))
        assertEquals("100.00 €", formatAmount(expenses(*Array(1000) { "0.1" }).total()))
        assertEquals(
            "90071992547409930.02 €",
            formatAmount(expenses("90071992547409930.01", "0.01").total()),
        )
    }
}
