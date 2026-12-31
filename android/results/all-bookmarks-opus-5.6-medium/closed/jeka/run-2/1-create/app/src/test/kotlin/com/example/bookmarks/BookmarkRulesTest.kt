package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun `an http or https address is valid`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
    }

    @Test
    fun `an address without scheme, without host or with a space is not valid`() {
        listOf("", "example.com", "ftp://example.com", "http://", "https://", "see http://a", "https://a b", "https://a\tb")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `title and address are trimmed`() {
        assertEquals(ValidBookmark("My site", "https://a.org"), validate("  My site ", " https://a.org  "))
    }

    @Test
    fun `a blank title or a wrong address gives no bookmark`() {
        assertNull(validate("", "https://a.org"))
        assertNull(validate("   ", "https://a.org"))
        assertNull(validate("My site", "a.org"))
        assertNull(validate("My site", "https:// "))
    }

    @Test
    fun `the first address of a text is found`() {
        assertEquals("https://a.org/x", firstAddress("https://a.org/x"))
        assertEquals("http://a.org", firstAddress("Look at\nhttp://a.org and https://b.org"))
        assertEquals("https://b.org", firstAddress("http:// is a scheme, https://b.org an address"))
    }

    @Test
    fun `a text without address gives none`() {
        assertNull(firstAddress(""))
        assertNull(firstAddress("example.com is not enough, nor http://"))
    }

    @Test
    fun `the punctuation around an address is left out`() {
        assertEquals("https://a.org/x", firstAddress("Read https://a.org/x."))
        assertEquals("https://a.org", firstAddress("My site (https://a.org), at last"))
        assertEquals("https://a.org", firstAddress("<https://a.org>"))
        assertEquals("https://a.org/Kotlin_(language)", firstAddress("See https://a.org/Kotlin_(language)!"))
    }
}
