package com.example.core

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {

    private fun inEachLanguage(block: () -> Unit) {
        val default = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG")).forEach {
                Locale.setDefault(it)
                block()
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `accepts positive amounts with at most two decimals, after a point or a comma`() = inEachLanguage {
        mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50", "0.01" to "0.01", "007" to "7.00",
            "12,5" to "12.50", "12,50" to "12.50", "0,01" to "0.01",
        ).forEach { (text, amount) -> assertEquals(text, BigDecimal(amount), parseAmount(text)) }
    }

    @Test
    fun `rejects any other amount`() {
        listOf(
            "", " ", "0", "0.00", "0,00", "-1", "+1", "12.505", "12,505", "12.", "12,", ".5", ",5", "1e3", "1 000",
            "abc", "NaN", "1.2.3", "1,2,3", "1,234.50", "1.234,50", "1.,5", "١٢",
        ).forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun `formats with two decimals and the given separator`() = inEachLanguage {
        assertEquals("1234.50 €", formatAmount(BigDecimal("1234.5"), '.'))
        assertEquals("1234,50 €", formatAmount(BigDecimal("1234.5"), ','))
        assertEquals("12,00 €", formatAmount(BigDecimal("12"), ','))
    }
}
