package com.example.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class ExpenseRulesTest {

    @Test
    fun labelIsTrimmed() {
        assertEquals("Rye bread", parseLabel("  Rye bread "))
    }

    @Test
    fun blankLabelIsRejected() {
        listOf("", "   ").forEach { assertNull("'$it'", parseLabel(it)) }
    }

    @Test
    fun validAmounts() {
        mapOf("12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00")
            .forEach { (input, expected) -> assertEquals(BigDecimal(expected), parseAmount(input)) }
    }

    @Test
    fun invalidAmounts() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.505", "12.500", "12.", ".5", ".", "1.2.3",
            "12,5", "1e3", "1 000", "abc", "NaN", "0x10", "12f", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun expenseNeedsBothFields() {
        assertEquals(Expense(label = "Bread", amount = BigDecimal("1.20")), parseExpense(" Bread ", "1.2"))
        assertNull(parseExpense(" ", "1.2"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun amountsAreFormattedWithTwoDecimalsInAnyLanguage() {
        val default = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                assertEquals("12.50 €", formatAmount(parseAmount("12.5")!!))
                assertEquals("1234567.00 €", formatAmount(parseAmount("1234567")!!))
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun totalIsExact() {
        assertEquals("0.00 €", total())
        assertEquals("20.30 €", total("12.50", "7.80"))
        assertEquals("100.00 €", total(*Array(1000) { "0.10" }))
        assertEquals("99999999999999999999.99 €", total("99999999999999999999.98", "0.01"))
    }

    private fun total(vararg amounts: String) =
        formatAmount(totalOf(amounts.map { parseExpense("x", it)!! }))
}
