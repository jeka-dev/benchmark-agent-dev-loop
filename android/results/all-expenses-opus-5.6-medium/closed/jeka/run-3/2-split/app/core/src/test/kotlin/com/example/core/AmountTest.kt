package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        val expected = mapOf("12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00")
        expected.forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.505", "12.", ".5", "12,5", "1e3", "1 000", "abc", "NaN", "1.2.3", "١٢",
        ).forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals in any language`() {
        val default = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                assertEquals("1234.50 €", formatAmount(parseAmount("1234.5")!!))
            }
        } finally {
            Locale.setDefault(default)
        }
    }
}
