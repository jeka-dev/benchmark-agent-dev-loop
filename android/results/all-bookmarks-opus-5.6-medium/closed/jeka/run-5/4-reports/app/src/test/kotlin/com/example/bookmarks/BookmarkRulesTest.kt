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
        listOf("", "http://", "https://", "example.com", "ftp://example.com", "see https://example.com")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `an address has no space`() {
        listOf("https://example.com/a b", "https:// example.com", "https://example.com\n", "https://a\u00A0b")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun `a bookmark is kept without its surrounding spaces`() {
        assertEquals(
            Draft("My site", "https://example.com"),
            validBookmark("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun `a bookmark needs a title and a valid address`() {
        assertNull(validBookmark("", "https://example.com"))
        assertNull(validBookmark("   ", "https://example.com"))
        assertNull(validBookmark("My site", "example.com"))
        assertNull(validBookmark("My site", ""))
    }

    @Test
    fun `a shared text gives its first web address, and its subject`() {
        assertEquals(
            Draft("A subject", "https://one.example/a"),
            draftOfSharedText("Read https://one.example/a\nthen http://two.example", "A subject"),
        )
    }

    @Test
    fun `a shared text may have no subject, or no web address`() {
        assertEquals(Draft("", "http://example.com"), draftOfSharedText("http://example.com", null))
        assertEquals(Draft("A subject", ""), draftOfSharedText("Nothing here: http://", "A subject"))
        assertEquals(Draft("", ""), draftOfSharedText(null, null))
    }

    @Test
    fun `the punctuation around a web address is not part of it`() {
        assertEquals("https://example.com/a", firstWebAddress("Look at https://example.com/a."))
        assertEquals("https://example.com/a", firstWebAddress("A site (https://example.com/a), to read"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
        assertEquals("https://example.com/?q=1", firstWebAddress("\"https://example.com/?q=1\"!"))
    }

    private val kotlin = Bookmark("Kotlin", "https://kotlinlang.org", id = 1)
    private val android = Bookmark("Android", "https://developer.android.com", id = 2)
    private val ete = Bookmark("Été 100%", "https://example.com/Summer", id = 3)
    private val all = listOf(kotlin, android, ete)

    @Test
    fun `the newest bookmarks come first`() {
        assertEquals(listOf(ete, android, kotlin), bookmarksToShow(all, ""))
    }

    @Test
    fun `the favorites come before the others, the newest first in both groups`() {
        val favoriteKotlin = kotlin.copy(isFavorite = true)
        val favoriteAndroid = android.copy(isFavorite = true)
        val old = Bookmark("Old", "https://old.example", id = 0)
        assertEquals(
            listOf(favoriteAndroid, favoriteKotlin, ete, old),
            bookmarksToShow(listOf(old, favoriteKotlin, favoriteAndroid, ete), ""),
        )
    }

    @Test
    fun `a search looks in the title and in the address, whatever the case`() {
        assertEquals(listOf(kotlin), bookmarksToShow(all, "KOTLIN"))
        assertEquals(listOf(android), bookmarksToShow(all, "Developer."))
        assertEquals(listOf(ete), bookmarksToShow(all, "summer"))
        assertEquals(listOf(ete), bookmarksToShow(all, "éTÉ"))
        assertEquals(listOf(ete), bookmarksToShow(all, "%"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "nowhere"))
    }

    @Test
    fun `a search keeps the order, and a blank one shows everything`() {
        val favorite = kotlin.copy(isFavorite = true)
        assertEquals(listOf(favorite, ete, android), bookmarksToShow(listOf(favorite, android, ete), "https"))
        assertEquals(listOf(ete, android, kotlin), bookmarksToShow(all, "  "))
    }

    @Test
    fun `http may be in upper case`() {
        assertTrue(isValidAddress("HTTPS://example.com"))
        assertEquals("Http://example.com", firstWebAddress("see Http://example.com"))
    }

    @Test
    fun `a link gives its title and its url, or empty fields`() {
        assertEquals(Draft("My site", "https://example.com"), draftOfLink("My site", "https://example.com"))
        assertEquals(Draft("", "https://example.com"), draftOfLink(null, "https://example.com"))
        assertEquals(Draft("My site", ""), draftOfLink("My site", null))
    }

    @Test
    fun `addresses are the same whatever the case of http and of the host, and the slash at the end`() {
        assertTrue(isSameAddress("https://example.com", "HTTPS://Example.COM/"))
        assertTrue(isSameAddress("http://example.com:8080/a", "http://EXAMPLE.com:8080/a/"))
        assertTrue(isSameAddress("https://example.com?q=A", "https://Example.com?q=A"))
    }

    @Test
    fun `addresses that differ by anything else are not the same`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun `an address already saved gets the new title, and stays a favorite`() {
        val draft = Draft("New", "https://example.com/")
        val saved = Bookmark("Old", "https://Example.com", id = 1)
        assertEquals(Bookmark("New", "https://example.com/"), bookmarkReplacing(emptyList(), draft))
        assertEquals(Bookmark("New", "https://Example.com"), bookmarkReplacing(listOf(saved), draft))
        assertEquals(
            Bookmark("New", "https://Example.com", isFavorite = true),
            bookmarkReplacing(listOf(saved.copy(isFavorite = true)), draft),
        )
    }

    @Test
    fun `an address saved many times by a former version becomes one bookmark`() {
        val saved = listOf(
            Bookmark("First", "https://example.com", id = 1, isFavorite = true),
            Bookmark("Second", "https://example.com/", id = 2),
        )
        assertEquals(
            Bookmark("New", "https://example.com/", isFavorite = true),
            bookmarkReplacing(saved, Draft("New", "https://EXAMPLE.com")),
        )
    }

    @Test
    fun `a deleted bookmark comes back at the same place`() {
        val bookmarks = listOf(kotlin.copy(isFavorite = true), android.copy(isFavorite = true), ete)
        val before = bookmarksToShow(bookmarks, "")
        bookmarks.forEach { assertEquals(before, bookmarksToShow(bookmarks - it + it, "")) }
    }

    @Test
    fun `a deletion can't be undone once its address is saved again`() {
        assertEquals(listOf(android), undoableAfterSaving("https://KOTLINLANG.org/", listOf(kotlin, android)))
        assertEquals(listOf(kotlin, android), undoableAfterSaving("https://other.example", listOf(kotlin, android)))
    }
}
