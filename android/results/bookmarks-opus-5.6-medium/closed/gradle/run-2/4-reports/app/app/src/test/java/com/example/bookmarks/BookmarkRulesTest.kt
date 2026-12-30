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

    @Test
    fun `the case of http does not matter`() {
        assertTrue(isValidAddress("HTTP://example.com"))
        assertTrue(isValidAddress("Https://example.com"))
        assertEquals("Https://example.com", firstWebAddress("See Https://example.com"))
    }

    @Test
    fun `addresses are the same whatever the case of http and of the host, and a final slash`() {
        assertTrue(isSameAddress("https://example.com/a", "https://example.com/a"))
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://EXAMPLE.com/a"))
        assertTrue(isSameAddress("http://Example.com:8080?q=A", "http://example.com:8080?q=A"))
    }

    @Test
    fun `addresses with any other difference are not the same`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
        assertFalse(isSameAddress("https://example.com/a/b", "https://example.com/ab"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun `a new address is added as an ordinary bookmark`() {
        assertEquals(
            BookmarkToWrite("Other", "https://other.example", isFavorite = false, replacedIds = emptyList()),
            bookmarkToWrite(
                BookmarkDraft("Other", "https://other.example"),
                listOf(oldest.copy(isFavorite = true), middle),
            ),
        )
    }

    @Test
    fun `an address already saved only changes the title of its bookmark`() {
        val draft = BookmarkDraft("New title", "HTTPS://KotlinLang.org/")

        assertEquals(
            BookmarkToWrite("New title", "https://kotlinlang.org", isFavorite = false, replacedIds = listOf(1)),
            bookmarkToWrite(draft, listOf(oldest, middle, newest)),
        )
        assertEquals(
            BookmarkToWrite("New title", "https://kotlinlang.org", isFavorite = true, replacedIds = listOf(1)),
            bookmarkToWrite(draft, listOf(oldest.copy(isFavorite = true), middle, newest)),
        )
    }

    @Test
    fun `an address saved several times by a previous version becomes one bookmark`() {
        val first = Bookmark(1, "First", "https://example.com", isFavorite = true)
        val second = Bookmark(2, "Second", "https://example.com/")

        assertEquals(
            BookmarkToWrite("Third", "https://example.com/", isFavorite = true, replacedIds = listOf(1, 2)),
            bookmarkToWrite(BookmarkDraft("Third", "https://example.com"), listOf(first, second)),
        )
    }

    @Test
    fun `undoing a deletion replaces no other bookmark`() {
        val sameAddress = Bookmark(4, "Same address, by a previous version", "https://kotlinlang.org/")
        val deletion = Deletion(oldest, newestId = 4)

        assertEquals(emptyList<Long>(), idsReplacedByUndo(deletion, emptyList()))
        assertEquals(emptyList<Long>(), idsReplacedByUndo(deletion, listOf(middle, newest, sameAddress)))
    }

    @Test
    fun `undoing a deletion replaces the bookmark saved since with the same address`() {
        val since = Bookmark(4, "Saved again", "https://KotlinLang.org/")
        val other = Bookmark(5, "Other", "https://other.example")

        assertEquals(
            listOf(4L),
            idsReplacedByUndo(Deletion(oldest, newestId = 3), listOf(middle, newest, since, other)),
        )
    }
}
