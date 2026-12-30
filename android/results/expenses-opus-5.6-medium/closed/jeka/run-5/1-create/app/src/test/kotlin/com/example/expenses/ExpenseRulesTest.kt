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
            "99999999999999999999.99" to "99999999999999999999.99",
        ).forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "1.2.3", "12,5", "1 000",
            " 12", "12\n", "1e3", "0x10", "NaN", "abc", "12€", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `keeps the label without its leading and trailing spaces`() {
        assertEquals(NewExpense("Fresh bread", BigDecimal("2.50")), parseExpense("  Fresh bread ", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals(BigDecimal("0.30"), totalOf(listOf(BigDecimal("0.10"), BigDecimal("0.20"))))
        assertEquals(BigDecimal("1000.00"), totalOf(List(100_000) { BigDecimal("0.01") }))
    }

    @Test
    fun `formats with two decimals whatever the locale`() {
        val locale = Locale.getDefault()
        try {
            listOf("en-US", "fr-FR", "ar-EG").forEach {
                Locale.setDefault(Locale.forLanguageTag(it))
                assertEquals("1234.50 €", formatAmount(BigDecimal("1234.5")))
                assertEquals("0.00 €", formatAmount(totalOf(emptyList())))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }
}
