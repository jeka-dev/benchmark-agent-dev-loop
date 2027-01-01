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
        assertTrue(isValidAddress("HTTPS://Example.com"))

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
        assertFalse(isValidAddress("https://example.com\n"))
    }

    @Test
    fun `a bookmark is kept without leading and trailing spaces`() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com"),
            validBookmark("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(validBookmark("", "https://example.com"))
        assertNull(validBookmark("   ", "https://example.com"))
        assertNull(validBookmark("My site", "example.com"))
        assertNull(validBookmark("My site", " https:// "))
    }

    @Test
    fun `a shared text gives its first web address, and its subject as title`() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com/a"),
            draftFromSharedText("Look:\nhttps://example.com/a and http://example.org", "My site"),
        )
    }

    @Test
    fun `a shared text may have no subject and no web address`() {
        assertEquals(BookmarkDraft("", "http://a.com"), draftFromSharedText("http://a.com", null))
        assertEquals(BookmarkDraft("Hi", ""), draftFromSharedText("nothing here, not even http://", "Hi"))
        assertEquals(BookmarkDraft("", ""), draftFromSharedText(null, null))
    }

    @Test
    fun `the punctuation around a web address is not part of it`() {
        assertEquals("https://example.com", firstWebAddress("Go to https://example.com."))
        assertEquals("https://example.com/a", firstWebAddress("My site (https://example.com/a), really"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
        assertEquals("https://example.com/?q=1", firstWebAddress("https://example.com/?q=1"))
    }

    private val kotlin = Bookmark(id = 1, title = "Kotlin", address = "https://kotlinlang.org")
    private val cafe = Bookmark(id = 2, title = "CAFÉ 100%", address = "https://example.com/Menu")
    private val jeka = Bookmark(id = 3, title = "JeKa", address = "https://jeka.dev")
    private val all = listOf(kotlin, cafe, jeka)

    @Test
    fun `a blank search shows all the bookmarks, the newest first`() {
        assertEquals(listOf(jeka, cafe, kotlin), bookmarksToShow(all, ""))
        assertEquals(listOf(jeka, cafe, kotlin), bookmarksToShow(all, "  "))
    }

    @Test
    fun `a search looks in the titles and the addresses, whatever the case`() {
        assertEquals(listOf(jeka), bookmarksToShow(all, "jEkA"))
        assertEquals(listOf(cafe), bookmarksToShow(all, "café"))
        assertEquals(listOf(cafe), bookmarksToShow(all, "COM/menu"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "nowhere"))
    }

    @Test
    fun `a search has no wildcard`() {
        assertEquals(listOf(cafe), bookmarksToShow(all, "%"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "_"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val favorites = listOf(kotlin.copy(favorite = true), cafe.copy(favorite = true), jeka, jeka.copy(id = 4))

        assertEquals(listOf(2L, 1L, 4L, 3L), bookmarksToShow(favorites, "").map { it.id })
    }

    @Test
    fun `a search keeps the order`() {
        val favorites = listOf(kotlin.copy(favorite = true), cafe, jeka)

        assertEquals(listOf(1L, 3L, 2L), bookmarksToShow(favorites, "https").map { it.id })
        assertEquals(listOf(1L, 3L), bookmarksToShow(favorites, "k").map { it.id })
    }

    @Test
    fun `two addresses are the same whatever the case of http and of the host`() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("http://example.com:8080?q=A", "http://EXAMPLE.com:8080?q=A"))

        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://me@example.com", "https://ME@example.com"))
    }

    @Test
    fun `two addresses are the same with or without a slash at the end`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://example.com/a"))

        assertFalse(isSameAddress("https://example.com/a/b", "https://example.com/ab"))
    }

    @Test
    fun `two addresses that differ otherwise are not the same`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
        assertFalse(isSameAddress("https://example.com", "https://example.com?q=1"))
    }

    @Test
    fun `a new address gives an ordinary bookmark`() {
        assertEquals(
            Bookmark(title = "New", address = "https://example.com"),
            bookmarkToSave(BookmarkDraft("New", "https://example.com"), emptyList()),
        )
    }

    @Test
    fun `an address already saved only changes its title, and stays a favorite`() {
        val draft = BookmarkDraft("New", "https://JEKA.dev/")

        assertEquals(
            Bookmark(title = "New", address = "https://jeka.dev"),
            bookmarkToSave(draft, listOf(jeka)),
        )
        assertEquals(
            Bookmark(title = "New", address = "https://jeka.dev", favorite = true),
            bookmarkToSave(draft, listOf(jeka.copy(favorite = true))),
        )
    }

    @Test
    fun `an address saved many times by a previous version is a favorite if one of them was`() {
        val same = listOf(jeka.copy(id = 1, address = "https://jeka.dev/", favorite = true), jeka)

        assertEquals(
            Bookmark(title = "New", address = "https://jeka.dev", favorite = true),
            bookmarkToSave(BookmarkDraft("New", "https://jeka.dev/"), same),
        )
    }

    @Test
    fun `undoing a deletion replaces the bookmark saved since with the same address`() {
        val savedSince = Bookmark(id = 4, title = "Again", address = "https://JEKA.dev/")

        assertEquals(
            listOf(savedSince),
            replacedByUndo(Deletion(jeka, newestId = 3), listOf(kotlin, cafe, savedSince)),
        )
    }

    @Test
    fun `undoing a deletion keeps the other bookmarks, older duplicates included`() {
        val duplicate = jeka.copy(id = 4)
        val savedSince = Bookmark(id = 5, title = "Other", address = "https://example.org")

        assertEquals(
            emptyList<Bookmark>(),
            replacedByUndo(Deletion(jeka, newestId = 4), listOf(kotlin, cafe, duplicate, savedSince)),
        )
    }

    @Test
    fun `a bookmark brought back is at the same place`() {
        val favorites = listOf(kotlin.copy(favorite = true), cafe.copy(favorite = true), jeka.copy(favorite = true))

        assertEquals(
            bookmarksToShow(favorites, ""),
            bookmarksToShow(favorites - favorites[1] + favorites[1], ""),
        )
    }
}
