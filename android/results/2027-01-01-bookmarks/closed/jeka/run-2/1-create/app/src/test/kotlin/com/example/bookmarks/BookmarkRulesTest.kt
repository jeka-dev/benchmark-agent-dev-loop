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
        assertFalse(isValidAddress("https://example.com\n"))
    }

    @Test
    fun `a bookmark is kept without leading and trailing spaces`() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com"),
            validBookmark("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(validBookmark("", "https://example.com"))
        assertNull(validBookmark("   ", "https://example.com"))
        assertNull(validBookmark("My site", "example.com"))
        assertNull(validBookmark("My site", " https:// "))
    }

    @Test
    fun `a shared text gives its first web address, and its subject as title`() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com/a"),
            draftFromSharedText("Look:\nhttps://example.com/a and http://example.org", "My site"),
        )
    }

    @Test
    fun `a shared text may have no subject and no web address`() {
        assertEquals(BookmarkDraft("", "http://a.com"), draftFromSharedText("http://a.com", null))
        assertEquals(BookmarkDraft("Hi", ""), draftFromSharedText("nothing here, not even http://", "Hi"))
        assertEquals(BookmarkDraft("", ""), draftFromSharedText(null, null))
    }

    @Test
    fun `the punctuation around a web address is not part of it`() {
        assertEquals("https://example.com", firstWebAddress("Go to https://example.com."))
        assertEquals("https://example.com/a", firstWebAddress("My site (https://example.com/a), really"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
        assertEquals("https://example.com/?q=1", firstWebAddress("https://example.com/?q=1"))
    }
}
