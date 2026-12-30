package com.example.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {
    @Test
    fun readsAPointAndAComma() {
        assertEquals(1250L, centsOf(" 12.5 "))
        assertEquals(1205L, centsOf("12,05"))
        listOf("", "0", "1.234", "-1", "a").forEach { assertNull(it, centsOf(it)) }
    }

    @Test
    fun showsTwoDecimals() {
        assertEquals("0.05 €", amountText(5, Locale.ENGLISH))
        assertEquals("12,50 €", amountText(1250, Locale.FRANCE))
    }
}
