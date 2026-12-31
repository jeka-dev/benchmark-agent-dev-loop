package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkTest {

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")

    @Test
    fun `an address starts with http or https, followed by something`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
        listOf("", "http://", "https://", "example.com", "ftp://example.com", "see https://example.com").forEach {
            assertFalse(it, isValidAddress(it))
        }
    }

    @Test
    fun `an address has no space`() {
        listOf("https://exa mple.com", "https:// ", "https://a\tb", "https://a\nb", "https://a\u00A0b").forEach {
            assertFalse(it, isValidAddress(it))
        }
    }

    @Test
    fun `a bookmark is added at first, trimmed`() {
        val bookmarks = listOf(kotlin).plusBookmark("  My site ", " http://example.com\n")!!
        assertEquals(listOf("My site" to "http://example.com", "Kotlin" to "https://kotlinlang.org"),
            bookmarks.map { it.title to it.address })
    }

    @Test
    fun `a bookmark that is not valid is not added`() {
        assertNull(listOf(kotlin).plusBookmark("  ", "https://example.com"))
        assertNull(listOf(kotlin).plusBookmark("Example", "example.com"))
    }

    @Test
    fun `only the deleted bookmark is removed, even among identical ones`() {
        val twice = listOf(kotlin).plusBookmark(kotlin.title, kotlin.address)!!
        assertEquals(2, twice.size)
        assertEquals(listOf(kotlin), twice.minusBookmark(twice.first().id))
    }

    @Test
    fun `a shared text gives its first address and its subject`() {
        assertEquals(
            Draft("Example", "https://example.com/a"),
            draftOf("Read https://example.com/a and http://example.com/b", "Example"),
        )
        assertEquals(Draft("", "http://example.com"), draftOf("http://example.com", null))
        assertEquals(Draft("Example", ""), draftOf("no address, http:// neither", "Example"))
        assertEquals(Draft("", ""), draftOf(null, null))
    }

    @Test
    fun `the punctuation around a shared address is left out`() {
        assertEquals("https://example.com/a", firstAddressIn("Look (https://example.com/a)."))
        assertEquals("https://example.com/?q=a", firstAddressIn("<https://example.com/?q=a>"))
        assertEquals("https://example.com/A_(b)", firstAddressIn("Is it https://example.com/A_(b)?"))
        assertEquals("https://example.com", firstAddressIn("http://... then https://example.com!"))
    }
}
