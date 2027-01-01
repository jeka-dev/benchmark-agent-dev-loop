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
    }

    @Test
    fun `a bookmark is kept without leading and trailing spaces`() {
        assertEquals(Draft("My site", "https://example.com"), validate("  My site ", " https://example.com  "))
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(validate("", "https://example.com"))
        assertNull(validate("   ", "https://example.com"))
        assertNull(validate("My site", "example.com"))
        assertNull(validate("My site", " https:// "))
    }

    @Test
    fun `the first web address of a shared text is used`() {
        assertEquals("https://a.com/x", firstWebAddress("Look: https://a.com/x and http://b.com"))
        assertEquals("http://b.com", firstWebAddress("https:// is a scheme\nhttp://b.com"))
        assertEquals("https://A.com/X", firstWebAddress("HTTPS://A.com/X"))
        assertNull(firstWebAddress("no address, not even example.com"))
    }

    @Test
    fun `the punctuation around a shared address is left out`() {
        assertEquals("https://a.com/x", firstWebAddress("Read https://a.com/x."))
        assertEquals("https://a.com/x", firstWebAddress("Read this (https://a.com/x), please"))
        assertEquals("https://a.com/x", firstWebAddress("<https://a.com/x>"))
        assertEquals("https://a.com/x_(y)", firstWebAddress("https://a.com/x_(y)"))
        assertEquals("https://a.com/?q=1", firstWebAddress("https://a.com/?q=1"))
    }

    @Test
    fun `the title of a shared text is its subject, if any`() {
        assertEquals(Draft("A page", "https://a.com"), draftFromSharedText("https://a.com", " A page "))
        assertEquals(Draft("", "https://a.com"), draftFromSharedText("https://a.com", null))
        assertEquals(Draft("", ""), draftFromSharedText(null, null))
    }

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val news = Bookmark(2, "News of the day", "https://example.com/Kotlin-news")
    private val maps = Bookmark(3, "Maps", "https://maps.example.com")

    @Test
    fun `a blank search shows all the bookmarks, the newest first`() {
        assertEquals(listOf(maps, news, kotlin), visibleBookmarks(listOf(kotlin, news, maps), ""))
        assertEquals(listOf(maps, news, kotlin), visibleBookmarks(listOf(kotlin, news, maps), "  "))
    }

    @Test
    fun `a search looks in the title and in the address, whatever the case`() {
        val all = listOf(kotlin, news, maps)
        assertEquals(listOf(news, kotlin), visibleBookmarks(all, "kOTLIN"))
        assertEquals(listOf(news), visibleBookmarks(all, "OF THE"))
        assertEquals(listOf(maps, news), visibleBookmarks(all, "Example.com"))
        assertEquals(emptyList<Bookmark>(), visibleBookmarks(all, "weather"))
    }

    @Test
    fun `a search has no wildcard`() {
        assertEquals(emptyList<Bookmark>(), visibleBookmarks(listOf(kotlin, news, maps), "%"))
        assertEquals(emptyList<Bookmark>(), visibleBookmarks(listOf(kotlin, news, maps), "k.tlin"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val first = kotlin.copy(favorite = true)
        val second = news.copy(favorite = true)
        val other = Bookmark(4, "Other", "https://other.org")
        val all = listOf(first, second, maps, other)
        assertEquals(listOf(second, first, other, maps), visibleBookmarks(all, ""))
        assertEquals(listOf(second, maps), visibleBookmarks(all, "example"))
    }
}
