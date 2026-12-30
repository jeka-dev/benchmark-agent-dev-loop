package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun `an address starts with http or https followed by something`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/page?q=1#top"))

        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun `an address has no space`() {
        assertFalse(isValidAddress("https://example.com/a page"))
        assertFalse(isValidAddress("https:// example.com"))
        assertFalse(isValidAddress("https://example.com\n"))
        assertFalse(isValidAddress("https://example.com/a\u00A0page"))
    }

    @Test
    fun `a bookmark is kept without its surrounding spaces`() {
        assertEquals(
            BookmarkDraft("My page", "https://example.com"),
            bookmarkDraftOf("  My page ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(bookmarkDraftOf("", "https://example.com"))
        assertNull(bookmarkDraftOf("   ", "https://example.com"))
        assertNull(bookmarkDraftOf("My page", ""))
        assertNull(bookmarkDraftOf("My page", "https:// "))
        assertNull(bookmarkDraftOf("My page", "example.com"))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://example.com/a", firstWebAddress("https://example.com/a"))
        assertEquals(
            "http://first.example/a?b=c",
            firstWebAddress("Look:\nhttp://first.example/a?b=c then https://second.example"),
        )
        assertEquals("https://example.com", firstWebAddress("http:// is not one, https://example.com is"))
    }

    @Test
    fun `a text may have no web address`() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("example.com, ftp://example.com and https://"))
        assertNull(firstWebAddress("https://..."))
    }

    @Test
    fun `the punctuation around a web address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Read https://example.com/a."))
        assertEquals("https://example.com/a", firstWebAddress("Good (https://example.com/a)!"))
        assertEquals("https://example.com/a", firstWebAddress("<https://example.com/a>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("Read https://example.com/a_(b), please"))
        assertEquals("https://example.com/a/", firstWebAddress("https://example.com/a/"))
    }
}
