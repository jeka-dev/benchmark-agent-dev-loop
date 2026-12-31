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
        listOf("https://exa mple.com", "https:// example.com", "https://a\tb", "https://a\nb", "https://a\u00A0b")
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
        assertNull(bookmarkOf("My site", "example.com"))
        assertNull(bookmarkOf("My site", ""))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://example.com/a?b=c", firstWebAddress("https://example.com/a?b=c"))
        assertEquals("http://one.com", firstWebAddress("Read http://one.com\nthen https://two.com"))
        assertEquals("https://two.com", firstWebAddress("After http:// comes https://two.com"))
    }

    @Test
    fun `a text may have no web address`() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("Nothing at example.com, nor http:// here"))
    }

    @Test
    fun `the punctuation around a web address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a."))
        assertEquals("https://example.com", firstWebAddress("My site (https://example.com), at last"))
        assertEquals("https://example.com", firstWebAddress("Me <https://example.com>"))
        assertEquals("https://example.com/K_(language)", firstWebAddress("See https://example.com/K_(language)!"))
    }

    private val kotlin = Bookmark(id = 1, title = "Kotlin", address = "https://kotlinlang.org")
    private val android = Bookmark(id = 2, title = "Android", address = "https://developer.android.com/kotlin")
    private val ete = Bookmark(id = 3, title = "Été 100%", address = "https://example.com")
    private val all = listOf(kotlin, android, ete)

    @Test
    fun `without search, all the bookmarks are shown, the newest first`() {
        assertEquals(listOf(ete, android, kotlin), bookmarksToShow(all, ""))
        assertEquals(listOf(ete, android, kotlin), bookmarksToShow(all, "   "))
    }

    @Test
    fun `a search looks in the title and in the address, whatever the case`() {
        assertEquals(listOf(android, kotlin), bookmarksToShow(all, "KOTLIN"))
        assertEquals(listOf(kotlin), bookmarksToShow(all, "kotlinLang"))
        assertEquals(listOf(ete), bookmarksToShow(all, "éTÉ"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "java"))
    }

    @Test
    fun `a search has no special character`() {
        assertEquals(listOf(ete), bookmarksToShow(all, "%"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "_"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, ".*"))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val bookmarks = (1L..4L).map {
            Bookmark(id = it, title = "Site $it", address = "https://example.com", favorite = it <= 2)
        }
        assertEquals(listOf(2L, 1L, 4L, 3L), bookmarksToShow(bookmarks, "").map { it.id })
        assertEquals(listOf(2L, 1L, 4L, 3L), bookmarksToShow(bookmarks, "site").map { it.id })
    }

    @Test
    fun `two addresses are the same whatever the case of http and of the host`() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("https://example.com:8080?q=a", "https://EXAMPLE.com:8080?q=a"))

        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://me@example.com", "https://ME@example.com"))
    }

    @Test
    fun `two addresses are the same with or without a slash at the end`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://Example.com/a"))

        assertFalse(isSameAddress("https://example.com/a/b", "https://example.com/ab"))
    }

    @Test
    fun `other differences make other addresses`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
        assertFalse(isSameAddress("https://example.com", "https://example.com/a"))
    }

    @Test
    fun `a bookmark with a new address is saved as it is`() {
        val bookmark = Bookmark(title = "New", address = "https://example.com")
        assertEquals(bookmark, bookmark.replacing(emptyList()))
    }

    @Test
    fun `a bookmark replaces the title of the former one, which stays a favorite`() {
        val former = Bookmark(id = 1, title = "Old", address = "https://example.com")
        val bookmark = Bookmark(title = "New", address = "https://Example.com/")

        assertEquals(
            Bookmark(title = "New", address = "https://example.com"),
            bookmark.replacing(listOf(former)),
        )
        assertEquals(
            Bookmark(title = "New", address = "https://example.com", favorite = true),
            bookmark.replacing(listOf(former.copy(favorite = true), former.copy(id = 2))),
        )
    }
}
