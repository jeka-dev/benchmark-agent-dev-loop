package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun `an address starts with http or https`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun `an address has something after its scheme`() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun `an address has no space`() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// "))
        assertFalse(isValidAddress("https://example.com/a\tb"))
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
        assertNull(bookmarkOf("My site", ""))
        assertNull(bookmarkOf("My site", "https://   "))
        assertNull(bookmarkOf("My site", "example.com"))
    }

    @Test
    fun `the first address of a text is found`() {
        assertEquals("https://example.com", firstAddressIn("https://example.com"))
        assertEquals("http://a.com/x", firstAddressIn("Look:\nhttp://a.com/x\nand https://b.com"))
        assertEquals("https://b.com", firstAddressIn("http:// is not one, https://b.com is"))
    }

    @Test
    fun `the punctuation around an address is not part of it`() {
        assertEquals("https://example.com/a", firstAddressIn("Read https://example.com/a."))
        assertEquals("https://example.com/a", firstAddressIn("Read it (https://example.com/a)!"))
        assertEquals("https://example.com/a", firstAddressIn("<https://example.com/a>"))
        assertEquals("https://example.com/K_(language)", firstAddressIn("https://example.com/K_(language)"))
    }

    @Test
    fun `a text may have no address`() {
        assertNull(firstAddressIn(""))
        assertNull(firstAddressIn("example.com, or http://"))
    }
}
