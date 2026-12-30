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

    @Test
    fun schemeIsAcceptedWhateverItsCase() {
        assertTrue(isValidAddress("HTTP://a.com"))
        assertEquals("Https://a.com", findAddress("See Https://a.com"))
    }

    @Test
    fun sameAddressWhateverTheCaseOfSchemeAndHost() {
        assertTrue(isSameAddress("https://example.com/Path", "HTTPS://Example.COM/Path"))
        assertTrue(isSameAddress("http://Example.com:8080?q=A", "http://example.com:8080?q=A"))
        assertTrue(isSameAddress("https://Me@Example.com", "https://Me@example.com"))
    }

    @Test
    fun sameAddressWithOrWithoutFinalSlash() {
        assertTrue(isSameAddress("https://example.com", "https://EXAMPLE.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://example.com/a"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/a//"))
    }

    @Test
    fun otherDifferencesMakeOtherAddresses() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/path", "https://example.com/Path"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun newAddressReplacesNothing() {
        assertEquals(
            BookmarkToSave("New", "https://b.com", favorite = false, replacedIds = emptyList()),
            bookmarkToSave(BookmarkInput("New", "https://b.com"), listOf(bookmark(1, favorite = true))),
        )
    }

    @Test
    fun knownAddressReplacesTheTitleAndKeepsTheFavorite() {
        val bookmarks = listOf(bookmark(1, "Old", "https://a.com", favorite = true), bookmark(2, "B", "https://b.com"))
        assertEquals(
            BookmarkToSave("New", "https://a.com", favorite = true, replacedIds = listOf(1)),
            bookmarkToSave(BookmarkInput("New", "https://A.com/"), bookmarks),
        )
    }

    @Test
    fun addressFormerlySavedManyTimesBecomesOneBookmark() {
        val bookmarks = listOf(bookmark(1, address = "https://a.com", favorite = true), bookmark(2, address = "https://a.com/"))
        assertEquals(
            BookmarkToSave("New", "https://a.com/", favorite = true, replacedIds = listOf(1, 2)),
            bookmarkToSave(BookmarkInput("New", "https://a.com"), bookmarks),
        )
    }

    @Test
    fun undoReplacesNothingWhenTheAddressWasNotSavedAgain() {
        val deletion = Deletion(bookmark(2, address = "https://a.com"), lastId = 3)
        assertEquals(
            emptyList<Long>(),
            idsReplacedByUndo(deletion, listOf(bookmark(3, address = "https://b.com"), bookmark(4, address = "https://c.com"))),
        )
    }

    @Test
    fun undoReplacesTheSameAddressSavedSinceTheDeletion() {
        val deletion = Deletion(bookmark(2, address = "https://a.com"), lastId = 3)
        assertEquals(listOf(4L), idsReplacedByUndo(deletion, listOf(bookmark(4, address = "https://A.com/"))))
    }

    @Test
    fun undoKeepsTheSameAddressThatWasAlreadyThere() {
        val deletion = Deletion(bookmark(2, address = "https://a.com"), lastId = 3)
        assertEquals(emptyList<Long>(), idsReplacedByUndo(deletion, listOf(bookmark(1), bookmark(3))))
    }

    private fun bookmark(id: Long, title: String = "T", address: String = "https://a.com", favorite: Boolean = false) =
        Bookmark(id, title, address, favorite)

    private fun idsShown(search: String, vararg bookmarks: Bookmark) =
        bookmarksToShow(bookmarks.toList(), search).map { it.id }
}
