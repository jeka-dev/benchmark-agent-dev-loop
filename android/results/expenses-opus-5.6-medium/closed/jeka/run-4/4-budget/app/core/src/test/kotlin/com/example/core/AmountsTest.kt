package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class AmountsTest {

    @Test
    fun validAmounts() {
        mapOf("12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "12,5" to "12.50", "12,50" to "12.50", "0,01" to "0.01")
            .forEach { (input, expected) -> assertEquals(BigDecimal(expected), parseAmount(input)) }
    }

    @Test
    fun invalidAmounts() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.505", "12.500", "12.", ".5", ".", "1.2.3",
            "12,505", "12,", ",5", ",", "1,2,3", "1,234.50", "1.234,50", "1e3", "1 000", "abc", "NaN", "0x10", "12f", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }

    @Test
    fun amountsAreFormattedWithTwoDecimalsAndTheGivenSeparator() {
        val default = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                assertEquals("12.50 €", formatAmount(parseAmount("12,5")!!, "."))
                assertEquals("12,50 €", formatAmount(parseAmount("12.5")!!, ","))
                assertEquals("1234567.00 €", formatAmount(parseAmount("1234567")!!, "."))
                assertEquals("1234567,00 €", formatAmount(parseAmount("1234567")!!, ","))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
