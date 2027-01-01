package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun `an address starts with http or https`() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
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
        assertFalse(isValidAddress("https://example.com/a\tb"))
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
        assertNull(bookmarkOf("My site", "https://   "))
        assertNull(bookmarkOf("My site", "example.com"))
    }

    @Test
    fun `the first address of a text is found`() {
        assertEquals("https://example.com", firstAddressIn("https://example.com"))
        assertEquals("http://a.com/x", firstAddressIn("Look:\nhttp://a.com/x\nand https://b.com"))
        assertEquals("https://b.com", firstAddressIn("http:// is not one, https://b.com is"))
    }

    @Test
    fun `the punctuation around an address is not part of it`() {
        assertEquals("https://example.com/a", firstAddressIn("Read https://example.com/a."))
        assertEquals("https://example.com/a", firstAddressIn("Read it (https://example.com/a)!"))
        assertEquals("https://example.com/a", firstAddressIn("<https://example.com/a>"))
        assertEquals("https://example.com/K_(language)", firstAddressIn("https://example.com/K_(language)"))
    }

    @Test
    fun `a text may have no address`() {
        assertNull(firstAddressIn(""))
        assertNull(firstAddressIn("example.com, or http://"))
    }

    @Test
    fun `the search looks in titles and addresses, whatever the case`() {
        val kotlin = Bookmark(id = 3, title = "Kotlin", address = "https://a.com")
        val other = Bookmark(id = 2, title = "Other", address = "https://b.com")
        val docs = Bookmark(id = 1, title = "Docs", address = "https://KOTLINLANG.org")
        val all = listOf(kotlin, other, docs)

        assertEquals(listOf(kotlin, docs), bookmarksToShow(all, "kOtLin"))
        assertEquals(listOf(other), bookmarksToShow(all, "b.com"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "%"))
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        val all = listOf(
            Bookmark(id = 2, title = "B", address = "https://b.com"),
            Bookmark(id = 1, title = "A", address = "https://a.com"),
        )

        assertEquals(all, bookmarksToShow(all, ""))
        assertEquals(all, bookmarksToShow(all, "  "))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val newestFirst = listOf(5L to false, 4L to true, 3L to false, 2L to true, 1L to false)
            .map { (id, favorite) -> Bookmark(id, "Site $id", "https://example.com/$id", favorite) }

        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), bookmarksToShow(newestFirst, "").map { it.id })
        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), bookmarksToShow(newestFirst, "site").map { it.id })
    }

    @Test
    fun `the case of http does not matter`() {
        assertTrue(isValidAddress("HTTPS://example.com"))
        assertFalse(isValidAddress("HTTP://"))
        assertEquals("Http://example.com", firstAddressIn("See Http://example.com."))
    }

    @Test
    fun `addresses are the same whatever the case of http and of the host`() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("http://example.com:8080?q=a", "http://EXAMPLE.com:8080?q=a"))
        assertTrue(isSameAddress("https://Me@example.com", "https://Me@Example.com"))
    }

    @Test
    fun `addresses are the same with or without a slash at the end`() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://Example.com/a"))
    }

    @Test
    fun `addresses that differ otherwise are not the same`() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://me@example.com", "https://Me@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun `a new address is saved as it is`() {
        val bookmark = Bookmark(title = "New", address = "https://example.com")

        assertEquals(bookmark, bookmarkReplacing(emptyList(), bookmark))
    }

    @Test
    fun `saving an address again only replaces the title`() {
        val saved = Bookmark(id = 7, title = "Old", address = "https://example.com", favorite = true)
        val again = Bookmark(title = "New", address = "https://Example.com/")

        assertEquals(
            Bookmark(title = "New", address = "https://example.com", favorite = true),
            bookmarkReplacing(listOf(saved), again),
        )
        assertFalse(bookmarkReplacing(listOf(saved.copy(favorite = false)), again).favorite)
    }

    @Test
    fun `an address saved many times by a former version stays a favorite if one of them was`() {
        val newest = Bookmark(id = 2, title = "B", address = "https://example.com/")
        val oldest = Bookmark(id = 1, title = "A", address = "https://example.com", favorite = true)

        assertEquals(
            Bookmark(title = "C", address = "https://example.com/", favorite = true),
            bookmarkReplacing(listOf(newest, oldest), Bookmark(title = "C", address = "https://example.com")),
        )
    }

    @Test
    fun `undoing a deletion replaces the address saved again since`() {
        val deletion = Deletion(Bookmark(id = 2, title = "A", address = "https://a.com"), newestId = 3)
        val other = Bookmark(id = 5, title = "Other", address = "https://b.com")
        val again = Bookmark(id = 4, title = "Again", address = "https://A.com/")

        assertEquals(listOf(again), replacedByUndo(deletion, listOf(other, again)))
    }

    @Test
    fun `undoing a deletion keeps the same address saved before by a former version`() {
        val deletion = Deletion(Bookmark(id = 2, title = "A", address = "https://a.com"), newestId = 3)
        val newer = Bookmark(id = 3, title = "B", address = "https://a.com")
        val older = Bookmark(id = 1, title = "C", address = "https://a.com")

        assertEquals(emptyList<Bookmark>(), replacedByUndo(deletion, listOf(newer, older)))
    }
}
