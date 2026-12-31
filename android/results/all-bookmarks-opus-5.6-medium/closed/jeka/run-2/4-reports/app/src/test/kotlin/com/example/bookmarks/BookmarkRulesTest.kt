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

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val android = Bookmark(2, "Android", "https://developer.android.com/Compose")
    private val jeka = Bookmark(3, "JeKa", "https://jeka.dev")

    private val all = listOf(kotlin, android, jeka)

    @Test
    fun `without search, all the bookmarks are shown, the newest first`() {
        assertEquals(listOf(jeka, android, kotlin), bookmarksToShow(all, ""))
        assertEquals(listOf(jeka, android, kotlin), bookmarksToShow(all, "  "))
    }

    @Test
    fun `the search looks in titles and addresses, whatever the case`() {
        assertEquals(listOf(kotlin), bookmarksToShow(all, "KOTLIN"))
        assertEquals(listOf(android), bookmarksToShow(all, "compose"))
        assertEquals(listOf(jeka, android), bookmarksToShow(all, ".DEV") + bookmarksToShow(all, "developer"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "python"))
    }

    @Test
    fun `the special characters of a search are ordinary ones`() {
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "%"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "k.tlin"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val oldFavorite = kotlin.copy(favorite = true)
        val newFavorite = android.copy(favorite = true)
        val newest = Bookmark(4, "Room", "https://room.dev")
        assertEquals(
            listOf(newFavorite, oldFavorite, newest, jeka),
            bookmarksToShow(listOf(oldFavorite, newFavorite, jeka, newest), ""),
        )
    }

    @Test
    fun `the search keeps the order`() {
        val favorite = kotlin.copy(favorite = true)
        assertEquals(listOf(favorite, jeka, android), bookmarksToShow(listOf(favorite, android, jeka), "https"))
    }

    @Test
    fun `the case of the scheme does not matter`() {
        assertTrue(isValidAddress("HTTPS://a.org"))
        assertEquals("Https://a.org", firstAddress("See Https://a.org."))
    }

    @Test
    fun `addresses are the same whatever the case of scheme and host, and the final slash`() {
        assertTrue(isSameAddress("https://a.org", "https://a.org"))
        assertTrue(isSameAddress("HTTPS://A.Org:80/x", "https://a.org:80/x"))
        assertTrue(isSameAddress("https://a.org", "https://a.org/"))
        assertTrue(isSameAddress("https://a.org/x/", "https://A.org/x"))
    }

    @Test
    fun `addresses are not the same when something else differs`() {
        assertFalse(isSameAddress("http://a.org", "https://a.org"))
        assertFalse(isSameAddress("https://a.org/x", "https://a.org/X"))
        assertFalse(isSameAddress("https://a.org?q=x", "https://a.org?q=X"))
        assertFalse(isSameAddress("https://a.org#x", "https://a.org#X"))
        assertFalse(isSameAddress("https://Me@a.org", "https://me@a.org"))
        assertFalse(isSameAddress("https://a.org", "https://www.a.org"))
    }

    @Test
    fun `a new address gives an ordinary bookmark`() {
        assertEquals(
            Bookmark(title = "A", address = "https://a.org"),
            replacementOf(emptyList(), ValidBookmark("A", "https://a.org")),
        )
    }

    @Test
    fun `an address already saved gets the new title, and stays a favorite`() {
        val saved = ValidBookmark("New", "https://A.org/")
        val ordinary = Bookmark(1, "Old", "https://a.org")
        assertEquals(Bookmark(title = "New", address = "https://a.org"), replacementOf(listOf(ordinary), saved))
        assertEquals(
            Bookmark(title = "New", address = "https://a.org", favorite = true),
            replacementOf(listOf(ordinary.copy(favorite = true)), saved),
        )
    }

    @Test
    fun `bookmarks that already share an address become one`() {
        val same = listOf(Bookmark(1, "1", "https://a.org", favorite = true), Bookmark(2, "2", "https://a.org/"))
        assertEquals(
            Bookmark(title = "New", address = "https://a.org/", favorite = true),
            replacementOf(same, ValidBookmark("New", "https://a.org")),
        )
    }

    @Test
    fun `undo replaces only what was saved with the same address since the deletion`() {
        val deleted = DeletedBookmark(Bookmark(2, "Deleted", "https://a.org"), newestId = 3)
        val sameAddressBefore = Bookmark(3, "Before", "https://a.org/")
        val sameAddressSince = Bookmark(4, "Since", "https://A.org")
        val otherSince = Bookmark(5, "Other", "https://b.org")
        assertEquals(
            listOf(sameAddressSince),
            replacedByUndo(deleted, listOf(sameAddressBefore, sameAddressSince, otherSince)),
        )
    }
}
