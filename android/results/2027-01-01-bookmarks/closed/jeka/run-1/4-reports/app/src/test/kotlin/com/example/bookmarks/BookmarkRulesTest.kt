package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
        assertFalse(isValidAddress("https://example.com/a\tb"))
    }

    @Test
    fun `a valid bookmark is trimmed`() {
        assertEquals(
            Draft("My site", "https://example.com"),
            Draft("  My site ", " https://example.com  ").toValidOrNull(),
        )
    }

    @Test
    fun `a blank title or a wrong address is refused`() {
        assertNull(Draft("", "https://example.com").toValidOrNull())
        assertNull(Draft("   ", "https://example.com").toValidOrNull())
        assertNull(Draft("My site", "example.com").toValidOrNull())
        assertNull(Draft("My site", "https:// ").toValidOrNull())
    }

    @Test
    fun `a shared text gives its first address, and its subject as title`() {
        assertEquals(
            Draft("News", "https://example.com/1"),
            sharedDraft("Read https://example.com/1 then\nhttp://example.com/2", "News"),
        )
    }

    @Test
    fun `a shared text may have no subject, or no address`() {
        assertEquals(Draft("", "http://example.com"), sharedDraft("http://example.com", null))
        assertEquals(Draft("News", ""), sharedDraft("Nothing here, not even after http://", "News"))
        assertEquals(Draft("", ""), sharedDraft(null, null))
    }

    @Test
    fun `the punctuation around a shared address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a, it is good."))
        assertEquals("https://example.com/a?b=c", firstWebAddress("(see https://example.com/a?b=c)."))
        assertEquals("https://example.com/A_(film)", firstWebAddress("https://example.com/A_(film)"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
    }

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val news = Bookmark(2, "Été 100%", "https://example.com/News")
    private val jeka = Bookmark(3, "JeKa", "https://jeka.dev")
    private val all = listOf(kotlin, news, jeka)

    @Test
    fun `without search, all the bookmarks are shown, the newest first`() {
        assertEquals(listOf(jeka, news, kotlin), all.shownFor(""))
        assertEquals(listOf(jeka, news, kotlin), all.shownFor("  "))
    }

    @Test
    fun `the search looks in the title and in the address, whatever the case`() {
        assertEquals(listOf(kotlin), all.shownFor("KOTLIN"))
        assertEquals(listOf(news), all.shownFor("example.com/news"))
        assertEquals(listOf(news), all.shownFor("éTÉ"))
        assertEquals(listOf(jeka, news, kotlin), all.shownFor("HTTPS"))
        assertEquals(emptyList<Bookmark>(), all.shownFor("nowhere"))
    }

    @Test
    fun `the search takes special characters as they are`() {
        assertEquals(listOf(news), all.shownFor("%"))
        assertEquals(emptyList<Bookmark>(), all.shownFor("_"))
        assertEquals(emptyList<Bookmark>(), all.shownFor(".*"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups, also in a search`() {
        val favoriteKotlin = kotlin.copy(favorite = true)
        val favoriteNews = news.copy(favorite = true)
        val newest = Bookmark(4, "Other", "https://example.org")
        val bookmarks = listOf(favoriteKotlin, favoriteNews, jeka, newest)
        assertEquals(listOf(favoriteNews, favoriteKotlin, newest, jeka), bookmarks.shownFor(""))
        assertEquals(listOf(favoriteKotlin, jeka), bookmarks.shownFor("k"))
    }

    private fun assertSame(a: String, b: String) = assertEquals(addressKey(a), addressKey(b))
    private fun assertOther(a: String, b: String) = assertNotEquals(addressKey(a), addressKey(b))

    @Test
    fun `the case of http and of the host, and a slash at the end, don't make another address`() {
        assertSame("https://example.com", "HTTPS://Example.COM")
        assertSame("https://example.com", "https://example.com/")
        assertSame("http://example.com:8080/Path", "Http://EXAMPLE.com:8080/Path/")
        assertSame("https://example.com?q=A", "https://Example.com?q=A")
        assertSame("https://Me@example.com", "https://Me@EXAMPLE.com")
    }

    @Test
    fun `any other difference makes another address`() {
        assertOther("http://example.com", "https://example.com")
        assertOther("https://example.com/path", "https://example.com/Path")
        assertOther("https://example.com?q=a", "https://example.com?q=A")
        assertOther("https://example.com#a", "https://example.com#A")
        assertOther("https://me@example.com", "https://Me@example.com")
        assertOther("https://example.com", "https://www.example.com")
        assertOther("https://example.com/a", "https://example.com/a/b")
    }

    @Test
    fun `a new address gives an ordinary bookmark`() {
        assertEquals(
            Bookmark(title = "JeKa", address = "https://jeka.dev"),
            bookmarkToSave(Draft("JeKa", "https://jeka.dev"), emptyList()),
        )
    }

    @Test
    fun `an address already saved gets the new title, and stays a favorite`() {
        val draft = Draft("New title", "https://JEKA.dev/")
        assertEquals(Bookmark(title = "New title", address = jeka.address), bookmarkToSave(draft, listOf(jeka)))
        assertEquals(
            Bookmark(title = "New title", address = jeka.address, favorite = true),
            bookmarkToSave(draft, listOf(Bookmark(1, "Old", "https://jeka.dev/", favorite = true), jeka)),
        )
    }

    @Test
    fun `undoing a deletion gives the same bookmark back`() {
        val favorite = news.copy(favorite = true)
        val restored = bookmarkToRestore(Deletion(favorite, lastId = 3), listOf(kotlin, jeka))
        assertEquals(favorite, restored)
        assertEquals(listOf(favorite, jeka, kotlin), listOf(kotlin, jeka, restored).shownFor(""))
    }

    @Test
    fun `undoing a deletion keeps the bookmark saved since with the same address`() {
        val again = Bookmark(4, "JeKa again", "https://JEKA.dev/")
        assertEquals(again, bookmarkToRestore(Deletion(jeka, lastId = 3), listOf(kotlin, again)))
        assertEquals(
            again.copy(favorite = true),
            bookmarkToRestore(Deletion(jeka.copy(favorite = true), lastId = 3), listOf(kotlin, again)),
        )
    }

    @Test
    fun `undoing a deletion ignores a duplicate that was already there`() {
        val duplicate = Bookmark(5, "Old duplicate", "https://jeka.dev/")
        assertEquals(jeka, bookmarkToRestore(Deletion(jeka, lastId = 5), listOf(duplicate)))
    }
}
