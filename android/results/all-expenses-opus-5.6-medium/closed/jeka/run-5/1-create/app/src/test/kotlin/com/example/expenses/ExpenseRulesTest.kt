package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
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
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", "12,5", "1e3", "1 000", "1.2.3",
            "abc", "NaN", "12 €", "12\n", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("2.50")), parseExpense("  Rye bread ", "2.5"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `formats amounts with two decimals whatever the locale`() {
        val locale = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("Total: 0.00 €", formatTotal(emptyList()))
        assertEquals("Total: 20.30 €", formatTotal(listOf(BigDecimal("12.50"), BigDecimal("7.80"))))
        assertEquals("Total: 100.00 €", formatTotal(List(1000) { BigDecimal("0.10") }))
        assertEquals(
            "Total: 100000000000000000000.00 €",
            formatTotal(listOf(BigDecimal("99999999999999999999.99"), BigDecimal("0.01"))),
        )
    }
}
