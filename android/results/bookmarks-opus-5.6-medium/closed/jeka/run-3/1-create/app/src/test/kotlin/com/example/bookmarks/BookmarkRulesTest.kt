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
        listOf("https://example.com/a b", "https:// example.com", "https://a\tb", "https://a\nb", "https://a\u00A0b")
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
        assertNull(bookmarkOf("My site", ""))
        assertNull(bookmarkOf("My site", "example.com"))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://a.com/x", firstWebAddress("https://a.com/x"))
        assertEquals("http://a.com", firstWebAddress("Look:\nhttp://a.com then https://b.com"))
        assertEquals("https://b.com", firstWebAddress("http:// is not one, https://b.com is"))
        assertNull(firstWebAddress("no address, not even example.com"))
    }

    @Test
    fun `the punctuation around a web address is not part of it`() {
        assertEquals("https://a.com", firstWebAddress("Read https://a.com, it is good"))
        assertEquals("https://a.com/x", firstWebAddress("A good one (https://a.com/x)."))
        assertEquals("https://a.com/K_(language)", firstWebAddress("See https://a.com/K_(language)!"))
        assertEquals("https://a.com/?q=1", firstWebAddress("\"https://a.com/?q=1\""))
    }

    @Test
    fun `a shared text fills the address, and its subject the title`() {
        assertEquals(Draft("News", "https://a.com"), draftOfSharedText("Read https://a.com", "News"))
        assertEquals(Draft("", "https://a.com"), draftOfSharedText("https://a.com", null))
        assertEquals(Draft("News", ""), draftOfSharedText("nothing here", "News"))
        assertEquals(Draft("", ""), draftOfSharedText(null, null))
    }
}
