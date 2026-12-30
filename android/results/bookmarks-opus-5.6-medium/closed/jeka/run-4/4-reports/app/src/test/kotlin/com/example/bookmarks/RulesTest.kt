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
        assertTrue(isValidAddress("HTTPS://Example.com"))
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
    fun `the first address of a text is found whatever the case of its scheme`() {
        assertEquals("HTTP://One.com", firstAddress("Look: HTTP://One.com and https://two.com"))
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

    @Test
    fun `the case of the scheme and of the host does not make another address`() {
        assertTrue(isSameAddress("http://example.com/a", "HTTP://Example.COM/a"))
        assertTrue(isSameAddress("https://example.com:8080?q=a", "Https://EXAMPLE.com:8080?q=a"))
        assertTrue(isSameAddress("https://Me@example.com", "https://Me@EXAMPLE.com"))
    }

    @Test
    fun `a slash at the end does not make another address`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://example.com/a"))
    }

    @Test
    fun `any other difference makes another address`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
        assertFalse(isSameAddress("https://example.com/a/b", "https://example.com/ab"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun `a bookmark with a new address is saved as it is`() {
        assertEquals(news, bookmarkReplacing(emptyList(), news))
    }

    @Test
    fun `a bookmark with a known address only replaces the title`() {
        val typed = Bookmark(title = "New title", address = "HTTPS://KotlinLang.org/")
        assertEquals(Bookmark(title = "New title", address = kotlin.address), bookmarkReplacing(listOf(kotlin), typed))
        assertEquals(
            Bookmark(title = "New title", address = kotlin.address, isFavorite = true),
            bookmarkReplacing(listOf(kotlin.copy(isFavorite = true)), typed),
        )
    }

    @Test
    fun `a bookmark replaces all those that a former version saved with its address`() {
        val duplicates = listOf(kotlin.copy(isFavorite = true), Bookmark(5, "Again", "https://kotlinlang.org/"))
        assertEquals(
            Bookmark(title = "New title", address = "https://kotlinlang.org/", isFavorite = true),
            bookmarkReplacing(duplicates, Bookmark(title = "New title", address = kotlin.address)),
        )
    }

    @Test
    fun `a bookmark brought back takes the place of the one saved again with its address`() {
        val again = Bookmark(4, "Again", "HTTPS://KotlinLang.org/")
        assertEquals(listOf(again), savedAgainSince(Deletion(kotlin, newestId = 3), listOf(news, android, again)))
    }

    @Test
    fun `a bookmark brought back leaves those that were already beside it`() {
        val duplicate = Bookmark(4, "Duplicate", kotlin.address)
        val other = Bookmark(5, "Other", "https://example.com/other")
        assertEquals(
            emptyList<Bookmark>(),
            savedAgainSince(Deletion(kotlin, newestId = 4), listOf(news, android, duplicate, other)),
        )
    }
}
