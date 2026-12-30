package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    @Test
    fun `amounts with at most two decimals are valid`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
        assertEquals(BigDecimal("99999999999999999999.99"), parseAmount("99999999999999999999.99"))
    }

    @Test
    fun `other amounts are not valid`() {
        val texts = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.505", "12.500", "12.", ".5", ".", "12,5",
            "1 000", "1.2.3", "1e3", "0x1F", "abc", "NaN", "12 €", "12\n", "١٢",
        )
        for (text in texts) assertNull("<$text>", parseAmount(text))
    }

    @Test
    fun `the label loses only its leading and trailing spaces`() {
        assertEquals(NewExpense("Rye  bread", BigDecimal("2.00")), parseExpense("  Rye  bread ", "2"))
    }

    @Test
    fun `an expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", ""))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `amounts are shown with two decimals in any locale`() {
        val locale = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
                assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun `the total is exact to the cent`() {
        fun total(vararg amounts: String) =
            formatAmount(totalOf(amounts.map { Expense(0, "x", parseAmount(it)!!) }))

        assertEquals("0.00 €", total())
        assertEquals("0.30 €", total("0.1", "0.2"))
        assertEquals("20.30 €", total("12.50", "7.8"))
        assertEquals("100.00 €", total(*Array(10_000) { "0.01" }))
        assertEquals("90071992547409930.01 €", total("90071992547409930", "0.01"))
    }
}
