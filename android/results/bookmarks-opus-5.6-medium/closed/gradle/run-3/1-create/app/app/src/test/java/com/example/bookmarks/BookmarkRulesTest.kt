package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressStartingWithHttpOrHttpsIsValid() {
        assertTrue(isValidAddress("http://example.com"))
        assertTrue(isValidAddress("https://example.com/a?b=c#d"))
        assertTrue(isValidAddress("https://a"))
    }

    @Test
    fun addressWithoutHttpOrHttpsIsNotValid() {
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun addressWithNothingAfterItsStartIsNotValid() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun addressWithSpaceIsNotValid() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
    }

    @Test
    fun draftIsTrimmed() {
        assertEquals(
            Draft("My site", "https://example.com"),
            validDraft("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun draftWithBlankTitleOrInvalidAddressIsRefused() {
        assertNull(validDraft("", "https://example.com"))
        assertNull(validDraft("   ", "https://example.com"))
        assertNull(validDraft("My site", "example.com"))
        assertNull(validDraft("My site", "https:// "))
    }

    @Test
    fun firstWebAddressOfTextIsFound() {
        assertEquals("https://example.com/a", firstWebAddress("https://example.com/a"))
        assertEquals(
            "http://one.example/x?y=z",
            firstWebAddress("Read this:\nhttp://one.example/x?y=z then https://two.example"),
        )
        assertEquals("https://example.com", firstWebAddress("Not http:// but https://example.com"))
    }

    @Test
    fun textWithoutWebAddressGivesNone() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("Nothing at example.com, nor after https://"))
    }

    @Test
    fun punctuationAroundWebAddressIsLeftOut() {
        assertEquals("https://example.com/a", firstWebAddress("See https://example.com/a."))
        assertEquals("https://example.com/", firstWebAddress("My site (https://example.com/), at last"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
        assertEquals(
            "https://example.com/Kotlin_(island)",
            firstWebAddress("https://example.com/Kotlin_(island)"),
        )
    }
}
