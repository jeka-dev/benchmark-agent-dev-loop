package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun `an address starts with http or https, followed by something`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))

        listOf("", "http://", "https://", "example.com", "ftp://example.com", "see https://example.com")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `an address has no space`() {
        listOf("https://exa mple.com", "https:// example.com", "https://a\tb", "https://a\nb", "https://a\u00A0b")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `a bookmark is kept without leading and trailing spaces`() {
        assertEquals(
            Bookmark(title = "My site", address = "https://example.com"),
            bookmarkOf("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(bookmarkOf("", "https://example.com"))
        assertNull(bookmarkOf("   ", "https://example.com"))
        assertNull(bookmarkOf("My site", "example.com"))
        assertNull(bookmarkOf("My site", ""))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://example.com/a?b=c", firstWebAddress("https://example.com/a?b=c"))
        assertEquals("http://one.com", firstWebAddress("Read http://one.com\nthen https://two.com"))
        assertEquals("https://two.com", firstWebAddress("After http:// comes https://two.com"))
    }

    @Test
    fun `a text may have no web address`() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("Nothing at example.com, nor http:// here"))
    }

    @Test
    fun `the punctuation around a web address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a."))
        assertEquals("https://example.com", firstWebAddress("My site (https://example.com), at last"))
        assertEquals("https://example.com", firstWebAddress("Me <https://example.com>"))
        assertEquals("https://example.com/K_(language)", firstWebAddress("See https://example.com/K_(language)!"))
    }
}
