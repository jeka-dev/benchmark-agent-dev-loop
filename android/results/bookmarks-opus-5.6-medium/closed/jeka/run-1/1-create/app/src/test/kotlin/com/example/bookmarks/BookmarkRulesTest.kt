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
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun `an address has no space`() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
        assertFalse(isValidAddress("https://example.com/a\tb"))
    }

    @Test
    fun `a bookmark is kept without leading and trailing spaces`() {
        assertEquals(
            ValidBookmark("My site", "https://example.com"),
            validateBookmark("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark with a blank title or an invalid address is refused`() {
        assertNull(validateBookmark("", "https://example.com"))
        assertNull(validateBookmark("   ", "https://example.com"))
        assertNull(validateBookmark("My site", "example.com"))
        assertNull(validateBookmark("My site", " https:// "))
    }

    @Test
    fun `the first address of a text is found`() {
        assertEquals("https://a.com/x", findFirstAddress("https://a.com/x"))
        assertEquals("http://a.com", findFirstAddress("Look at http://a.com and https://b.com"))
        assertEquals("https://b.com", findFirstAddress("Not http:// but\nhttps://b.com\nhere"))
        assertEquals("https://a.com", findFirstAddress("https://a.com\u00a0here"))
    }

    @Test
    fun `the punctuation around an address is not part of it`() {
        assertEquals("https://a.com/x", findFirstAddress("Read https://a.com/x."))
        assertEquals("https://a.com", findFirstAddress("My site (https://a.com), at last"))
        assertEquals("https://a.com", findFirstAddress("<https://a.com>"))
        assertEquals("https://a.com/K_(lang)", findFirstAddress("See https://a.com/K_(lang)!"))
        assertEquals("https://a.com/?q=1", findFirstAddress("https://a.com/?q=1"))
    }

    @Test
    fun `a text may have no address`() {
        assertNull(findFirstAddress(""))
        assertNull(findFirstAddress("example.com, or https://..."))
    }
}
