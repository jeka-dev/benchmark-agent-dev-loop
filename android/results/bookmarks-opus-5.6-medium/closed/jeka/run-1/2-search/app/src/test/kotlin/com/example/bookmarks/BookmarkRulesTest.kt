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

    @Test
    fun `the search looks in the title and in the address, whatever the case`() {
        val kotlin = Bookmark(id = 1, title = "Kotlin", address = "https://jetbrains.com")
        val android = Bookmark(id = 2, title = "Android", address = "https://example.com/KOTLIN")
        val other = Bookmark(id = 3, title = "Other", address = "https://example.com")
        val all = listOf(other, android, kotlin)

        assertEquals(listOf(android, kotlin), visibleBookmarks(all, "kotLIN"))
        assertEquals(listOf(kotlin), visibleBookmarks(all, "JetBrains"))
        assertEquals(emptyList<Bookmark>(), visibleBookmarks(all, "nothing"))
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        val all = listOf(Bookmark(id = 2, title = "B", address = "http://b"), Bookmark(id = 1, title = "A", address = "http://a"))

        assertEquals(all, visibleBookmarks(all, ""))
        assertEquals(all, visibleBookmarks(all, "  "))
    }

    @Test
    fun `the favorites come first, and the newest first in both groups`() {
        val all = (1L..5L).map { Bookmark(id = it, title = "T$it", address = "http://a", favorite = it == 2L || it == 4L) }

        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), visibleBookmarks(all, "").map { it.id })
        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), visibleBookmarks(all, "t").map { it.id })
    }
}
