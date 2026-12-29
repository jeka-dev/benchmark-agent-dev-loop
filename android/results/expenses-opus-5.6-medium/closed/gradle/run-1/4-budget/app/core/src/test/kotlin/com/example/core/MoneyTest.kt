package com.example.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `reads an amount with at most two decimals`() {
        val expected = mapOf(
            "12" to "12.00", "12.5" to "12.50", "12.50" to "12.50",
            "0.01" to "0.01", "0.1" to "0.10", "007" to "7.00", "1000000" to "1000000.00",
        )
        expected.forEach { (text, shown) -> assertEquals(text, shown, Money.parse(text)?.toString()) }
    }

    @Test
    fun `reads a comma as a point`() {
        for (text in listOf("12.5", "12.50", "0.01", "1000000.99")) {
            assertEquals(Money.parse(text)!!, Money.parse(text.replace('.', ',')))
        }
        assertEquals("12.50", Money.parse("12,5").toString())
    }

    @Test
    fun `is shown with two decimals and the given separator`() {
        for ((text, point, comma) in listOf(
            Triple("12", "12.00", "12,00"),
            Triple("12.5", "12.50", "12,50"),
            Triple("0,01", "0.01", "0,01"),
            Triple("1234567,8", "1234567.80", "1234567,80"),
        )) {
            assertEquals(point, Money.parse(text)!!.format("."))
            assertEquals(comma, Money.parse(text)!!.format(","))
        }
        assertEquals("0,00", Money.ZERO.format(","))
    }

    @Test
    fun `rejects anything else`() {
        val invalid = listOf(
            "", " ", "0", "0.0", "0.00", "-1", "+1", "1.234", "0.001", "12.", ".5", ".", "1.2.3",
            "0,00", "1,234", "12,", ",5", ",", "1,2,3", "1,234.50", "1.234,50", "1.,5", "-1,5",
            "1e3", "0x10", "abc", "12 €", " 12", "12\n", "NaN", "Infinity", "١٢",
        )
        invalid.forEach { assertNull("<$it>", Money.parse(it)) }
    }

    @Test
    fun `is shown the same way in every locale`() {
        val default = Locale.getDefault()
        try {
            for (tag in listOf("fr-FR", "ar-EG", "hi-IN-u-nu-deva")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("1234.50", Money.parse("1234.5").toString())
            }
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `is compared by value`() {
        assertTrue(Money.parse("100.01")!! > Money.parse("100")!!)
        assertTrue(Money.parse("9.99")!! < Money.parse("10")!!)
        assertEquals(0, Money.parse("100")!!.compareTo(Money.parse("100,00")!!))
    }

    @Test
    fun `sums exactly`() {
        assertEquals("0.00", emptyList<Money>().sum().toString())
        assertEquals("0.30", listOf("0.10", "0.20").sum())
        assertEquals("100.00", List(10_000) { "0.01" }.sum())
    }

    @Test
    fun `does not overflow`() {
        assertEquals("184467440737095516.15", listOf("92233720368547758.07", "92233720368547758.08").sum())
        assertEquals("100000000000000000000000000.01", listOf("100000000000000000000000000", "0.01").sum())
    }

    private fun List<String>.sum() = map { Money.parse(it)!! }.sum().toString()
}
