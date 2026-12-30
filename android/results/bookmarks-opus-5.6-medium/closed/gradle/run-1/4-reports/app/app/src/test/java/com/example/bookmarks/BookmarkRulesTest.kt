package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {
    @Test
    fun `an address starts with http or https`() {
        assertTrue(isValidAddress("http://example.com"))
        assertTrue(isValidAddress("https://example.com/a?b=c#d"))
        assertTrue(isValidAddress("HTTPS://Example.com"))
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun `an address has at least one character after its scheme`() {
        assertTrue(isValidAddress("http://a"))
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun `an address has no space`() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
        assertFalse(isValidAddress("https://example.com\n"))
    }

    @Test
    fun `a bookmark is kept without its leading and trailing spaces`() {
        assertEquals(
            NewBookmark("My page", "https://example.com"),
            newBookmarkOrNull("  My page ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(newBookmarkOrNull("", "https://example.com"))
        assertNull(newBookmarkOrNull("   ", "https://example.com"))
        assertNull(newBookmarkOrNull("My page", "example.com"))
        assertNull(newBookmarkOrNull("My page", " https:// "))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://example.com", firstWebAddress("https://example.com"))
        assertEquals(
            "http://first.example/a",
            firstWebAddress("Look at\nhttp://first.example/a and https://second.example"),
        )
        assertEquals("https://example.com", firstWebAddress("http:// then https://example.com"))
    }

    @Test
    fun `a text may have no web address`() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("example.com"))
        assertNull(firstWebAddress("It starts with https://..."))
    }

    @Test
    fun `the punctuation around a web address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Read https://example.com/a."))
        assertEquals("https://example.com/a", firstWebAddress("A page (https://example.com/a)!"))
        assertEquals("https://example.com/a", firstWebAddress("<https://example.com/a>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b), yes"))
        assertEquals("https://example.com/?q=a", firstWebAddress("\"https://example.com/?q=a\""))
    }

    private val kotlin = Bookmark(4, "Kotlin", "https://kotlinlang.org")
    private val android = Bookmark(3, "Android", "https://developer.android.com")
    private val compose = Bookmark(2, "Compose", "https://developer.android.com/compose")
    private val gradle = Bookmark(1, "Gradle", "https://gradle.org")
    private val newestFirst = listOf(kotlin, android, compose, gradle)

    @Test
    fun `a blank search shows all the bookmarks`() {
        assertEquals(newestFirst, bookmarksToShow(newestFirst, ""))
        assertEquals(newestFirst, bookmarksToShow(newestFirst, "  "))
    }

    @Test
    fun `a search looks in the title and in the address whatever the case`() {
        assertEquals(listOf(gradle), bookmarksToShow(newestFirst, "gRADLe"))
        assertEquals(listOf(kotlin), bookmarksToShow(newestFirst, "LANG.org"))
        assertEquals(listOf(android, compose), bookmarksToShow(newestFirst, "android"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(newestFirst, "python"))
    }

    @Test
    fun `the favorites come first and the newest first in both groups`() {
        val favoriteAndroid = android.copy(isFavorite = true)
        val favoriteGradle = gradle.copy(isFavorite = true)

        assertEquals(
            listOf(favoriteAndroid, favoriteGradle, kotlin, compose),
            bookmarksToShow(listOf(kotlin, favoriteAndroid, compose, favoriteGradle), ""),
        )
    }

    @Test
    fun `a search keeps the favorites first`() {
        val favoriteCompose = compose.copy(isFavorite = true)

        assertEquals(
            listOf(favoriteCompose, android),
            bookmarksToShow(listOf(kotlin, android, favoriteCompose, gradle), "android"),
        )
    }

    @Test
    fun `two addresses are the same whatever the case of the scheme and of the host`() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("http://example.com:8080?q=a", "http://EXAMPLE.com:8080?q=a"))
        assertTrue(isSameAddress("https://me@example.com", "https://me@Example.com"))
    }

    @Test
    fun `two addresses are the same with or without a slash at the end`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://Example.com/a"))
    }

    @Test
    fun `two addresses are different when anything else differs`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://me@example.com", "https://Me@example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com//a"))
    }

    @Test
    fun `a bookmark with a new address is saved as it is`() {
        val new = NewBookmark("Kotlin", "https://kotlinlang.org")

        assertEquals(new, new.replacing(emptyList()))
    }

    @Test
    fun `a bookmark with a known address only replaces the title`() {
        val new = NewBookmark("New title", "https://KOTLINLANG.org/")

        assertEquals(
            NewBookmark("New title", "https://kotlinlang.org", isFavorite = false),
            new.replacing(listOf(kotlin)),
        )
        assertEquals(
            NewBookmark("New title", "https://kotlinlang.org", isFavorite = true),
            new.replacing(listOf(kotlin.copy(isFavorite = true))),
        )
    }

    @Test
    fun `a bookmark replaces all those with its address and stays a favorite if one was`() {
        val older = Bookmark(1, "Older", "https://kotlinlang.org/", isFavorite = true)

        assertEquals(
            NewBookmark("New title", "https://kotlinlang.org", isFavorite = true),
            NewBookmark("New title", "https://kotlinlang.org/").replacing(listOf(kotlin, older)),
        )
    }

    @Test
    fun `undoing a deletion replaces what was saved since with the same address`() {
        val deletion = Deletion(compose, newestId = kotlin.id)
        val savedAgain = Bookmark(5, "Again", "https://Developer.android.com/compose/")

        assertEquals(
            listOf(savedAgain),
            replacedByUndo(listOf(savedAgain, kotlin, android, gradle), deletion),
        )
    }

    @Test
    fun `undoing a deletion keeps the other bookmarks`() {
        // Saved by a version which didn't compare the addresses.
        val duplicate = Bookmark(5, "Duplicate", compose.address)
        val savedSince = Bookmark(6, "Python", "https://python.org")
        val deletion = Deletion(compose, newestId = duplicate.id)

        assertEquals(
            emptyList<Bookmark>(),
            replacedByUndo(listOf(savedSince, duplicate, kotlin, android, gradle), deletion),
        )
    }
}
