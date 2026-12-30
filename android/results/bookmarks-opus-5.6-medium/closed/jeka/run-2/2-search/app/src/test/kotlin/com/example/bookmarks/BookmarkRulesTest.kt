package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressStartsWithHttpOrHttps() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun addressHasSomethingAfterItsScheme() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun addressHasNoSpace() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https://example.com/a\tb"))
        assertFalse(isValidAddress("https:// "))
    }

    @Test
    fun bookmarkIsKeptWithoutSurroundingSpaces() {
        assertEquals(
            BookmarkInput("My site", "https://example.com"),
            checkBookmark("  My site ", " https://example.com\n"),
        )
    }

    @Test
    fun bookmarkNeedsTitleAndValidAddress() {
        assertNull(checkBookmark("", "https://example.com"))
        assertNull(checkBookmark("   ", "https://example.com"))
        assertNull(checkBookmark("My site", "example.com"))
        assertNull(checkBookmark("My site", " https:// "))
    }

    @Test
    fun firstAddressOfTextIsFound() {
        assertEquals("https://a.com/x", findAddress("https://a.com/x"))
        assertEquals("http://a.com", findAddress("Look:\nhttp://a.com and https://b.com"))
        assertEquals("https://b.com", findAddress("http:// is not one, https://b.com is"))
        assertEquals("https://a.com", findAddress("at https://a.com\u00A0today"))
    }

    @Test
    fun textWithoutAddressGivesNone() {
        assertNull(findAddress(""))
        assertNull(findAddress("nothing at example.com"))
        assertNull(findAddress("https://..."))
    }

    @Test
    fun punctuationAroundAddressIsLeftOut() {
        assertEquals("https://a.com/x", findAddress("Read https://a.com/x."))
        assertEquals("https://a.com/x", findAddress("Good (see https://a.com/x)!"))
        assertEquals("https://a.com/x", findAddress("<https://a.com/x>"))
        assertEquals("https://a.com/x_(y)", findAddress("Read https://a.com/x_(y), please"))
        assertEquals("https://a.com/?q=1", findAddress("https://a.com/?q=1"))
    }

    @Test
    fun newestBookmarksComeFirst() {
        assertEquals(listOf(3L, 2L, 1L), idsShown("", bookmark(1), bookmark(3), bookmark(2)))
    }

    @Test
    fun favoritesComeFirstAndNewestFirstInBothGroups() {
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            idsShown("", bookmark(1, favorite = true), bookmark(2), bookmark(3, favorite = true), bookmark(4)),
        )
    }

    @Test
    fun searchLooksInTitleAndAddressWhateverTheCase() {
        val kotlin = bookmark(1, "Kotlin", "https://lang.org")
        val android = bookmark(2, "Mobile", "https://Android.com")
        assertEquals(listOf(1L), idsShown("kOTL", kotlin, android))
        assertEquals(listOf(2L), idsShown("aNDROID.", kotlin, android))
        assertEquals(listOf(2L, 1L), idsShown("HTTPS", kotlin, android))
        assertEquals(emptyList<Long>(), idsShown("swift", kotlin, android))
    }

    @Test
    fun blankSearchShowsEverything() {
        assertEquals(listOf(2L, 1L), idsShown("  ", bookmark(1), bookmark(2)))
    }

    @Test
    fun searchKeepsTheOrder() {
        assertEquals(
            listOf(1L, 4L, 3L),
            idsShown(
                "site",
                bookmark(1, "Site", favorite = true),
                bookmark(2, "Other", favorite = true),
                bookmark(3, "Site"),
                bookmark(4, "Site"),
            ),
        )
    }

    private fun bookmark(id: Long, title: String = "T", address: String = "https://a.com", favorite: Boolean = false) =
        Bookmark(id, title, address, favorite)

    private fun idsShown(search: String, vararg bookmarks: Bookmark) =
        bookmarksToShow(bookmarks.toList(), search).map { it.id }
}
