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

    private val kotlin = Bookmark(id = 1, title = "Kotlin", address = "https://kotlinlang.org")
    private val news = Bookmark(id = 2, title = "Daily News", address = "https://example.com/Today")
    private val jeka = Bookmark(id = 3, title = "JeKa 100%", address = "https://jeka.dev")

    @Test
    fun `a blank search shows all the bookmarks, the newest first`() {
        val all = listOf(kotlin, news, jeka)
        assertEquals(listOf(jeka, news, kotlin), bookmarksToShow(all, ""))
        assertEquals(listOf(jeka, news, kotlin), bookmarksToShow(all, "  "))
    }

    @Test
    fun `a search looks in the title and the address, whatever the case`() {
        val all = listOf(jeka, news, kotlin)
        assertEquals(listOf(news), bookmarksToShow(all, "daily n"))
        assertEquals(listOf(news), bookmarksToShow(all, "TODAY"))
        assertEquals(listOf(jeka, kotlin), bookmarksToShow(all, "k"))
        assertEquals(listOf(jeka), bookmarksToShow(all, "%"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "absent"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val oldFavorite = kotlin.copy(favorite = true)
        val newFavorite = news.copy(favorite = true)
        val newest = Bookmark(id = 4, title = "Newest", address = "https://k.com")
        val all = listOf(newest, jeka, newFavorite, oldFavorite)
        assertEquals(listOf(newFavorite, oldFavorite, newest, jeka), bookmarksToShow(all, ""))
        assertEquals(listOf(oldFavorite, newest, jeka), bookmarksToShow(all, "k"))
    }
}
