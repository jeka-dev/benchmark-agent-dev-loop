package com.example.expenses

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun acceptsAmountsWithAtMostTwoDecimals() {
        assertEquals(BigDecimal("12.00"), parseAmount("12"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.5"))
        assertEquals(BigDecimal("12.50"), parseAmount("12.50"))
        assertEquals(BigDecimal("0.01"), parseAmount("0.01"))
    }

    @Test
    fun refusesOtherAmounts() {
        val invalid = listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.", ".5", "12.345", "12.500", "12,50", "1 000",
            "1e3", "0x10", "abc", "NaN", "1.2.3", "٣",
        )
        for (text in invalid) assertNull("'$text'", parseAmount(text))
    }

    @Test
    fun trimsTheLabel() {
        assertEquals(ExpenseInput("Rye bread", BigDecimal("2.00")), parseExpense("  Rye bread ", "2"))
    }

    @Test
    fun refusesABlankLabelOrAnInvalidAmount() {
        assertNull(parseExpense("", "2"))
        assertNull(parseExpense("   ", "2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun formatsWithTwoDecimals() {
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5")))
        assertEquals("0.00 €", formatAmount(BigDecimal.ZERO))
        assertEquals("1234567.00 €", formatAmount(BigDecimal("1234567")))
    }

    @Test
    fun totalIsExact() {
        fun total(vararg amounts: String) =
            formatAmount(totalOf(amounts.map { Expense(label = "x", amount = parseAmount(it)!!) }))

        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.8"))
        assertEquals("100.00 €", total(*Array(1000) { "0.1" }))
        assertEquals("100000000000000000000.01 €", total("100000000000000000000", "0.01"))
    }
}
