package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class AmountsTest {
    @Test
    fun acceptsPositiveAmountsWithAtMostTwoDecimals() {
        val expected = mapOf(
            "12" to "12", "12.5" to "12.5", "12.50" to "12.50", "0.01" to "0.01", "007" to "7",
            "12,5" to "12.5", "12,50" to "12.50", "0,01" to "0.01",
            "99999999999999999999.99" to "99999999999999999999.99",
        )
        expected.forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun rejectsOtherAmounts() {
        listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.", "12,", ".5", ",5", "12.345", "12,345", "12.500",
            "1.2.3", "1,2,3", "1,234.50", "1.234,50", "12.,5", "1e3", "abc", "NaN", "12 €", "1 000", " 12",
            "12\n", "0x10", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun showsTwoDecimalsAfterTheSeparator() {
        assertEquals("12.00 €", formatAmount(BigDecimal("12"), "."))
        assertEquals("12.50 €", formatAmount(BigDecimal("12.5"), "."))
        assertEquals("12,50 €", formatAmount(BigDecimal("12.5"), ","))
        assertEquals("1234567,89 €", formatAmount(BigDecimal("1234567.89"), ","))
    }

    @Test
    fun formatDependsOnlyOnTheSeparator() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            assertEquals("1234.50 €", formatAmount(BigDecimal("1234.5"), "."))
        } finally {
            Locale.setDefault(before)
        }
    }
}
