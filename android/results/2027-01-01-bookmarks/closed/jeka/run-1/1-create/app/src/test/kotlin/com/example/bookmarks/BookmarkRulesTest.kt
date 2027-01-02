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
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
        assertFalse(isValidAddress("https://example.com/a\tb"))
    }

    @Test
    fun `a valid bookmark is trimmed`() {
        assertEquals(
            Draft("My site", "https://example.com"),
            Draft("  My site ", " https://example.com  ").toValidOrNull(),
        )
    }

    @Test
    fun `a blank title or a wrong address is refused`() {
        assertNull(Draft("", "https://example.com").toValidOrNull())
        assertNull(Draft("   ", "https://example.com").toValidOrNull())
        assertNull(Draft("My site", "example.com").toValidOrNull())
        assertNull(Draft("My site", "https:// ").toValidOrNull())
    }

    @Test
    fun `a shared text gives its first address, and its subject as title`() {
        assertEquals(
            Draft("News", "https://example.com/1"),
            sharedDraft("Read https://example.com/1 then\nhttp://example.com/2", "News"),
        )
    }

    @Test
    fun `a shared text may have no subject, or no address`() {
        assertEquals(Draft("", "http://example.com"), sharedDraft("http://example.com", null))
        assertEquals(Draft("News", ""), sharedDraft("Nothing here, not even after http://", "News"))
        assertEquals(Draft("", ""), sharedDraft(null, null))
    }

    @Test
    fun `the punctuation around a shared address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a, it is good."))
        assertEquals("https://example.com/a?b=c", firstWebAddress("(see https://example.com/a?b=c)."))
        assertEquals("https://example.com/A_(film)", firstWebAddress("https://example.com/A_(film)"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
    }
}
