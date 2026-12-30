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
        assertTrue(isValidAddress("https://a"))
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun `an address has something after its scheme`() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun `an address has no space`() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// "))
        assertFalse(isValidAddress("https://example.com\n"))
    }

    @Test
    fun `a bookmark is kept without its leading and trailing spaces`() {
        assertEquals(
            NewBookmark("My example", "https://example.com"),
            newBookmark("  My example ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(newBookmark("", "https://example.com"))
        assertNull(newBookmark("   ", "https://example.com"))
        assertNull(newBookmark("Example", ""))
        assertNull(newBookmark("Example", "example.com"))
        assertNull(newBookmark("Example", "https://  "))
    }

    @Test
    fun `the first web address of a text is found`() {
        assertEquals("https://example.com/a", firstWebAddress("https://example.com/a"))
        assertEquals(
            "http://first.example/a",
            firstWebAddress("Look at\nhttp://first.example/a and https://second.example"),
        )
        assertEquals("https://example.com", firstWebAddress("Not http:// but https://example.com"))
    }

    @Test
    fun `a text can have no web address`() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("Nothing on example.com"))
        assertNull(firstWebAddress("Only https://"))
    }

    @Test
    fun `the punctuation around a web address is left out`() {
        assertEquals("https://example.com/a", firstWebAddress("Read https://example.com/a."))
        assertEquals("https://example.com/a", firstWebAddress("Read it (https://example.com/a)!"))
        assertEquals("https://example.com/a", firstWebAddress("Read <https://example.com/a>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
        assertEquals("https://example.com/?q=a,b", firstWebAddress("https://example.com/?q=a,b"))
    }

    @Test
    fun `the search looks in titles and addresses whatever the case`() {
        val kotlin = Bookmark(1, "Kotlin language", "https://example.com/a")
        val android = Bookmark(2, "Android", "https://example.org/KOTLIN")
        val other = Bookmark(3, "Other", "https://example.net")
        val bookmarks = listOf(kotlin, android, other)

        assertEquals(listOf(android, kotlin), bookmarksToShow(bookmarks, "kOtLiN"))
        assertEquals(listOf(kotlin), bookmarksToShow(bookmarks, "n l"))
        assertEquals(listOf(other), bookmarksToShow(bookmarks, "EXAMPLE.NET"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(bookmarks, "nowhere"))
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        val bookmarks = listOf(Bookmark(2, "B", "https://b"), Bookmark(1, "A", "https://a"))

        assertEquals(bookmarks, bookmarksToShow(bookmarks, ""))
        assertEquals(bookmarks, bookmarksToShow(bookmarks, "   "))
    }

    @Test
    fun `the favorites come first and the newest first in both groups`() {
        val bookmarks = listOf(
            Bookmark(1, "A", "https://a", isFavorite = true),
            Bookmark(2, "B", "https://b"),
            Bookmark(3, "C", "https://c", isFavorite = true),
            Bookmark(4, "D", "https://d"),
        )

        assertEquals(listOf(3L, 1L, 4L, 2L), bookmarksToShow(bookmarks, "").map(Bookmark::id))
        assertEquals(listOf(3L, 1L, 4L, 2L), bookmarksToShow(bookmarks, "HTTPS").map(Bookmark::id))
    }

    @Test
    fun `the scheme of an address can be in upper case`() {
        assertTrue(isValidAddress("HTTPS://example.com"))
        assertFalse(isValidAddress("HTTPS://"))
        assertEquals("Http://example.com", firstWebAddress("See Http://example.com."))
    }

    @Test
    fun `the case of the scheme and of the host does not make another address`() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("http://example.com:80?q", "http://EXAMPLE.com:80?q"))
        assertTrue(isSameAddress("https://me@example.com", "https://me@Example.com"))
    }

    @Test
    fun `a slash at the end does not make another address`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://EXAMPLE.com/a"))
    }

    @Test
    fun `any other difference makes another address`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://example.com/@A", "https://example.com/@a"))
        assertFalse(isSameAddress("https://me@example.com", "https://ME@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
        assertFalse(isSameAddress("https://example.com/a/b", "https://example.com/ab"))
    }

    @Test
    fun `a bookmark saved again only changes its title`() {
        val again = NewBookmark("New", "https://EXAMPLE.com/")

        assertEquals(again, again.replacing(emptyList()))
        assertEquals(
            NewBookmark("New", "https://example.com", isFavorite = false),
            again.replacing(listOf(Bookmark(1, "Old", "https://example.com"))),
        )
        assertEquals(
            NewBookmark("New", "https://example.com", isFavorite = true),
            again.replacing(listOf(Bookmark(1, "Old", "https://example.com", isFavorite = true))),
        )
    }

    @Test
    fun `a bookmark takes the place of all those with its address`() {
        val replaced = listOf(
            Bookmark(1, "Older", "https://example.com/", isFavorite = true),
            Bookmark(2, "Newer", "https://example.com"),
        )

        assertEquals(
            NewBookmark("New", "https://example.com", isFavorite = true),
            NewBookmark("New", "https://Example.com").replacing(replaced),
        )
    }

    @Test
    fun `a deleted bookmark takes the place of the one saved since with its address`() {
        val other = Bookmark(2, "Other", "https://example.org")
        val again = Bookmark(4, "Again", "https://EXAMPLE.com/")
        val deletion = Deletion(Bookmark(1, "Deleted", "https://example.com"), lastId = 2)

        assertEquals(listOf(again), deletion.savedAgain(listOf(other, again)))
    }

    @Test
    fun `a deleted bookmark leaves those that were already in the list`() {
        val duplicate = Bookmark(2, "Duplicate", "https://example.com/")
        val since = Bookmark(4, "Since", "https://example.org")
        val deletion = Deletion(Bookmark(1, "Deleted", "https://example.com"), lastId = 2)

        assertEquals(emptyList<Bookmark>(), deletion.savedAgain(listOf(duplicate, since)))
    }

    @Test
    fun `a deleted bookmark comes back at the same place`() {
        val deleted = Bookmark(2, "B", "https://b", isFavorite = true)
        val others = listOf(
            Bookmark(1, "A", "https://a", isFavorite = true),
            Bookmark(3, "C", "https://c", isFavorite = true),
            Bookmark(4, "D", "https://d"),
        )

        assertEquals(
            listOf(3L, 2L, 1L, 4L),
            bookmarksToShow(others + deleted, "").map(Bookmark::id),
        )
    }
}
