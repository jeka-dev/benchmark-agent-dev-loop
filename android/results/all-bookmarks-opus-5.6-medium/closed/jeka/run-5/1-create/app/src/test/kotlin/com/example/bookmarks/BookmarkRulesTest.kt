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
        listOf("https://example.com/a b", "https:// example.com", "https://example.com\n", "https://a\u00A0b")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `a bookmark is kept without its surrounding spaces`() {
        assertEquals(
            Draft("My site", "https://example.com"),
            validBookmark("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(validBookmark("", "https://example.com"))
        assertNull(validBookmark("   ", "https://example.com"))
        assertNull(validBookmark("My site", "example.com"))
        assertNull(validBookmark("My site", ""))
    }

    @Test
    fun `a shared text gives its first web address, and its subject`() {
        assertEquals(
            Draft("A subject", "https://one.example/a"),
            draftOfSharedText("Read https://one.example/a\nthen http://two.example", "A subject"),
        )
    }

    @Test
    fun `a shared text may have no subject, or no web address`() {
        assertEquals(Draft("", "http://example.com"), draftOfSharedText("http://example.com", null))
        assertEquals(Draft("A subject", ""), draftOfSharedText("Nothing here: http://", "A subject"))
        assertEquals(Draft("", ""), draftOfSharedText(null, null))
    }

    @Test
    fun `the punctuation around a web address is not part of it`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a."))
        assertEquals("https://example.com/a", firstWebAddress("A site (https://example.com/a), to read"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
        assertEquals("https://example.com/?q=1", firstWebAddress("\"https://example.com/?q=1\"!"))
    }
}
