package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {

    @Test
    fun `an address starts with http or https`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
        for (address in listOf("", "example.com", "ftp://example.com", "http:/a", "see https://example.com")) {
            assertFalse(address, isValidAddress(address))
        }
    }

    @Test
    fun `an address has at least one character after the scheme`() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun `an address has no space`() {
        for (address in listOf("https://exa mple.com", "https:// ", "https://a\tb", "https://a\nb", "https://a\u00A0b")) {
            assertFalse(address, isValidAddress(address))
        }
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
        assertNull(bookmarkOf("My site", " https:// "))
    }

    @Test
    fun `the first address of a text is found`() {
        assertEquals("https://example.com/a?b=c", firstAddress("https://example.com/a?b=c"))
        assertEquals("http://one.com", firstAddress("Look:\nhttp://one.com\nand https://two.com"))
    }

    @Test
    fun `a text may have no address`() {
        assertNull(firstAddress(""))
        assertNull(firstAddress("example.com, or http:// alone, or https://..."))
    }

    @Test
    fun `the punctuation around an address is not part of it`() {
        assertEquals("https://example.com/", firstAddress("Read https://example.com/."))
        assertEquals("https://example.com", firstAddress("My site (https://example.com), at last"))
        assertEquals("https://example.com", firstAddress("<https://example.com>"))
        assertEquals("https://example.com/Kotlin_(island)", firstAddress("(see https://example.com/Kotlin_(island))"))
    }

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val news = Bookmark(2, "Daily News", "https://example.com/today")
    private val android = Bookmark(3, "Android", "https://developer.android.com/kotlin")

    @Test
    fun `the newest bookmarks come first`() {
        assertEquals(listOf(android, news, kotlin), bookmarksToShow(listOf(kotlin, news, android), ""))
    }

    @Test
    fun `the favorites come before the others, the newest first in both groups`() {
        val favorites = listOf(kotlin, news).map { it.copy(isFavorite = true) }
        val games = Bookmark(4, "Games", "https://example.com/games")
        assertEquals(
            listOf(favorites[1], favorites[0], games, android),
            bookmarksToShow(favorites + android + games, ""),
        )
    }

    @Test
    fun `the search is in the title and the address, whatever the case`() {
        val all = listOf(kotlin, news, android)
        assertEquals(listOf(android, kotlin), bookmarksToShow(all, "KOTLIN"))
        assertEquals(listOf(news), bookmarksToShow(all, "ly ne"))
        assertEquals(listOf(news), bookmarksToShow(all, "Example.com/T"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "absent"))
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        assertEquals(listOf(android, news, kotlin), bookmarksToShow(listOf(kotlin, news, android), "  "))
    }

    @Test
    fun `the search does not change the order`() {
        val favorite = kotlin.copy(isFavorite = true)
        assertEquals(listOf(favorite, android), bookmarksToShow(listOf(favorite, news, android), "kotlin"))
    }
}
