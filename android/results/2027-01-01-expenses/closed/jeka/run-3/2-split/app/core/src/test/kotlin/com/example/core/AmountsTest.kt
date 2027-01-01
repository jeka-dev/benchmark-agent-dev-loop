package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {

    @Test
    fun `accepts positive amounts with at most two decimals`() {
        val expected = mapOf(
            "12" to "12.00 €", "12.5" to "12.50 €", "12.50" to "12.50 €", "0.01" to "0.01 €",
            "99999999999999999999.99" to "99999999999999999999.99 €",
        )
        expected.forEach { (text, shown) -> assertEquals(shown, formatAmount(parseAmount(text)!!)) }
    }

    @Test
    fun `rejects other amounts`() {
        listOf(
            "", " ", "0", "0.00", "-1", "+1", "12.345", "12.", ".5", "12,5", "1e3", "1.2.3", "abc", "12 €", "NaN", "١٢",
        ).forEach { assertNull("'$it'", parseAmount(it)) }
    }
}
