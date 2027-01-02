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
        assertTrue(isValidAddress("HTTPS://Example.com"))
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

    @Test
    fun `addresses are the same whatever the case of http and of the host, and the slash at the end`() {
        val address = "https://example.com/Path"
        listOf(address, "HTTPS://example.com/Path", "https://Example.COM/Path", "https://example.com/Path/")
            .forEach { assertTrue(it, isSameAddress(address, it)) }
        assertTrue(isSameAddress("http://a.com", "HTTP://A.com/"))
        assertTrue(isSameAddress("http://a.com:80?q=B", "http://A.com:80?q=B"))
    }

    @Test
    fun `addresses with any other difference are not the same`() {
        assertFalse(isSameAddress("https://a.com/path", "https://a.com/Path"))
        assertFalse(isSameAddress("https://a.com?q=b", "https://a.com?q=B"))
        assertFalse(isSameAddress("https://a.com#b", "https://a.com#B"))
        assertFalse(isSameAddress("https://me@a.com", "https://Me@a.com"))
        assertFalse(isSameAddress("http://a.com", "https://a.com"))
        assertFalse(isSameAddress("https://a.com", "https://www.a.com"))
    }

    @Test
    fun `a new address is saved as an ordinary bookmark`() {
        assertEquals(
            Bookmark(title = "New", address = "https://a.com"),
            bookmarkToSave(Draft("New", "https://a.com"), same = emptyList()),
        )
    }

    @Test
    fun `an address saved again only changes the title, and stays a favorite`() {
        val ordinary = Bookmark(1, "Old", "https://a.com")
        val draft = Draft("New", "https://A.com/")
        assertEquals(Bookmark(title = "New", address = "https://a.com"), bookmarkToSave(draft, listOf(ordinary)))
        assertEquals(
            Bookmark(title = "New", address = "https://a.com", favorite = true),
            bookmarkToSave(draft, listOf(ordinary.copy(favorite = true))),
        )
    }

    @Test
    fun `the parameters of a link are decoded`() {
        assertEquals(
            Draft("Café & C++ 100%", "https://a.com/?q=1&r=a b#top"),
            draftFromLink("bookmarks://add?title=Caf%C3%A9+%26%20C%2B%2B%20100%25&url=https%3A%2F%2Fa.com%2F%3Fq%3D1%26r%3Da%20b%23top"),
        )
        assertEquals(Draft("A", "https://a.com/?q=1"), draftFromLink("bookmarks://add?url=https://a.com/?q=1&title=A"))
    }

    @Test
    fun `a parameter missing from a link leaves its field empty`() {
        assertEquals(Draft("", "https://a.com"), draftFromLink("bookmarks://add?url=https%3A%2F%2Fa.com"))
        assertEquals(Draft("A", ""), draftFromLink("bookmarks://add?title=A"))
        assertEquals(Draft("", ""), draftFromLink("bookmarks://add?title=&subtitle=B"))
        assertEquals(Draft("", ""), draftFromLink("bookmarks://add"))
    }

    @Test
    fun `a parameter badly encoded is shown as it is`() {
        assertEquals(Draft("100%", "https://a.com"), draftFromLink("bookmarks://add?title=100%&url=https://a.com"))
    }

    @Test
    fun `a restored bookmark replaces the one saved with its address since the deletion`() {
        val deleted = DeletedBookmark(Bookmark(2, "Old", "https://a.com"), newestId = 3)
        val other = Bookmark(3, "Other", "https://b.com")
        val savedSince = Bookmark(4, "New", "https://A.com/")
        assertEquals(listOf(savedSince), replacedByRestored(deleted, listOf(other, savedSince)))
        assertEquals(emptyList<Bookmark>(), replacedByRestored(deleted, listOf(other)))
    }

    @Test
    fun `a restored bookmark does not replace one that was in the list with it`() {
        val deleted = DeletedBookmark(Bookmark(1, "One", "https://a.com"), newestId = 2)
        assertEquals(emptyList<Bookmark>(), replacedByRestored(deleted, listOf(Bookmark(2, "Duplicate", "https://a.com"))))
    }
}
