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

    private val oldest = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val middle = Bookmark(2, "Été en ville", "https://example.com/Summer")
    private val newest = Bookmark(3, "News", "https://news.example/kotlin")

    @Test
    fun `the newest bookmark is shown first`() {
        assertEquals(
            listOf(newest, middle, oldest),
            shownBookmarks(listOf(oldest, newest, middle), ""),
        )
    }

    @Test
    fun `the favorites are shown before the others, the newest first in both groups`() {
        val favorites = listOf(oldest, middle).map { it.copy(isFavorite = true) }
        val newer = Bookmark(4, "Newer", "https://newer.example")

        assertEquals(
            listOf(favorites[1], favorites[0], newer, newest),
            shownBookmarks(favorites + newest + newer, ""),
        )
    }

    @Test
    fun `a search looks into titles and addresses, whatever the case`() {
        val all = listOf(oldest, middle, newest)

        assertEquals(listOf(newest, oldest), shownBookmarks(all, "KOTLIN"))
        assertEquals(listOf(middle), shownBookmarks(all, "summer"))
        assertEquals(listOf(middle), shownBookmarks(all, "éTÉ EN"))
        assertEquals(emptyList<Bookmark>(), shownBookmarks(all, "nowhere"))
        assertEquals(emptyList<Bookmark>(), shownBookmarks(all, "%"))
    }

    @Test
    fun `a search keeps the favorites first`() {
        val favorite = oldest.copy(isFavorite = true)

        assertEquals(
            listOf(favorite, newest),
            shownBookmarks(listOf(favorite, middle, newest), "kotlin"),
        )
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        assertEquals(listOf(newest, oldest), shownBookmarks(listOf(oldest, newest), "   "))
    }
}
