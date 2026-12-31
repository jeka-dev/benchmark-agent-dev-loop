package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `amounts with at most two decimals are valid`() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun `other amounts are not valid`() {
        val invalid = listOf(
            "", " ", "abc", "0", "0.00", "-1", "+1", "12.", ".5", "12.505", "12.500", "12,50", "1.2.3",
            "1e3", "1 000", " 12", "12 ", "12\n", "NaN", "0x1F", "12f", "١٢",
        )
        invalid.forEach { assertNull("'$it' should be rejected", parseAmount(it)) }
    }

    @Test
    fun `the label is trimmed, and its inner spaces are kept`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.20")), parseExpense("  Rye bread ", "3.2"))
    }

    @Test
    fun `an expense needs a label and a valid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense("   ", "12"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `amounts are shown with two decimals, whatever the language`() {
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
    fun `the total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(totalOf(emptyList())))
        assertEquals("0.30 €", formatAmount(totalOf(listOf(BigDecimal("0.10"), BigDecimal("0.20")))))
        assertEquals("1000.00 €", formatAmount(totalOf(List(100_000) { BigDecimal("0.01") })))
        assertEquals(
            "99999999999999999999.99 €",
            formatAmount(totalOf(listOf(parseAmount("99999999999999999999")!!, parseAmount("0.99")!!))),
        )
    }
}
