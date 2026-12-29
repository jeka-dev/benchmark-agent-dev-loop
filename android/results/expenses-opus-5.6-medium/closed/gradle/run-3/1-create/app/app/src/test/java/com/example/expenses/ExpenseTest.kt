package com.example.expenses

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {
    @Test
    fun `accepts a positive amount with at most two decimals`() {
        val valid = mapOf(
            "12" to "12.00",
            "12.5" to "12.50",
            "12.50" to "12.50",
            "0.01" to "0.01",
            "007" to "7.00",
            "99999999999999999999.99" to "99999999999999999999.99",
        )
        valid.forEach { (text, expected) -> assertEquals(text, BigDecimal(expected), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.500", "12.", ".5", ".", "12,50", "1.2.3",
            "1e3", "1E1", "abc", "12 €", " 12", "12\n", "1 000", "0x10", "NaN", "Infinity", "١٢",
        )
        invalid.forEach { assertNull("<$it>", parseAmount(it)) }
    }

    @Test
    fun `trims the label but keeps its inner spaces`() {
        assertEquals(NewExpense("Rye  bread", BigDecimal("2.50")), parseExpense("  Rye  bread\t", "2.5"))
    }

    @Test
    fun `rejects a blank label or an amount that is not valid`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
        assertNull(parseExpense("Bread", ""))
    }

    @Test
    fun `formats with two decimals in every locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "fr-FR", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
                assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `total is exact`() {
        fun total(vararg amounts: String) =
            formatAmount(amounts.mapIndexed { i, amount -> Expense(i.toLong(), "x", BigDecimal(amount)) }.total())

        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.80"))
        assertEquals("0.30 €", total("0.10", "0.20"))
        assertEquals("100.00 €", total(*Array(10_000) { "0.01" }))
        assertEquals("100000000000000000000.00 €", total("99999999999999999999.99", "0.01"))
    }
}
