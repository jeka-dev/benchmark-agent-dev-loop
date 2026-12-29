package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class ExpenseRulesTest {
    @Test
    fun acceptsPositiveAmountsWithAtMostTwoDecimals() {
        val expected = mapOf(
            "12" to "12.00 €", "12.5" to "12.50 €", "12.50" to "12.50 €",
            "0.01" to "0.01 €", "007" to "7.00 €",
            "99999999999999999999.99" to "99999999999999999999.99 €",
        )
        expected.forEach { (text, shown) -> assertEquals(shown, formatAmount(parseAmount(text)!!)) }
    }

    @Test
    fun rejectsOtherAmounts() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.345", "12.500", "12,50", "1.2.3",
            "1e3", "abc", "NaN", "12 €", "1 000", " 12", "12\n", "0x10", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun trimsTheLabel() {
        assertEquals(NewExpense("Rye bread", BigDecimal("3.20")), parseExpense("  Rye bread ", "3.20"))
    }

    @Test
    fun rejectsABlankLabelOrAnInvalidAmount() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense(" \t ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun totalIsExact() {
        assertEquals("0.00 €", formatAmount(total(emptyList())))
        assertEquals("20.30 €", formatAmount(total(listOf(BigDecimal("12.5"), BigDecimal("7.80")))))
        assertEquals("100.00 €", formatAmount(total(List(1000) { BigDecimal("0.1") })))
    }

    @Test
    fun formatDoesNotDependOnTheLocale() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            assertEquals("1234.50 €", formatAmount(BigDecimal("1234.5")))
        } finally {
            Locale.setDefault(before)
        }
    }
}
