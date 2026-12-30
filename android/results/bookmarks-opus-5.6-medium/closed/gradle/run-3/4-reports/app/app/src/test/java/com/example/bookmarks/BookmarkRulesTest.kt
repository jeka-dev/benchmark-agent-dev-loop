package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressStartingWithHttpOrHttpsIsValid() {
        assertTrue(isValidAddress("http://example.com"))
        assertTrue(isValidAddress("https://example.com/a?b=c#d"))
        assertTrue(isValidAddress("https://a"))
        assertTrue(isValidAddress("HTTPS://example.com"))
    }

    @Test
    fun addressWithoutHttpOrHttpsIsNotValid() {
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun addressWithNothingAfterItsStartIsNotValid() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun addressWithSpaceIsNotValid() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
    }

    @Test
    fun draftIsTrimmed() {
        assertEquals(
            Draft("My site", "https://example.com"),
            validDraft("  My site ", " https://example.com  "),
        )
    }

    @Test
    fun draftWithBlankTitleOrInvalidAddressIsRefused() {
        assertNull(validDraft("", "https://example.com"))
        assertNull(validDraft("   ", "https://example.com"))
        assertNull(validDraft("My site", "example.com"))
        assertNull(validDraft("My site", "https:// "))
    }

    @Test
    fun firstWebAddressOfTextIsFound() {
        assertEquals("https://example.com/a", firstWebAddress("https://example.com/a"))
        assertEquals(
            "http://one.example/x?y=z",
            firstWebAddress("Read this:\nhttp://one.example/x?y=z then https://two.example"),
        )
        assertEquals("https://example.com", firstWebAddress("Not http:// but https://example.com"))
    }

    @Test
    fun textWithoutWebAddressGivesNone() {
        assertNull(firstWebAddress(""))
        assertNull(firstWebAddress("Nothing at example.com, nor after https://"))
    }

    @Test
    fun punctuationAroundWebAddressIsLeftOut() {
        assertEquals("https://example.com/a", firstWebAddress("See https://example.com/a."))
        assertEquals("https://example.com/", firstWebAddress("My site (https://example.com/), at last"))
        assertEquals("https://example.com", firstWebAddress("<https://example.com>"))
        assertEquals(
            "https://example.com/Kotlin_(island)",
            firstWebAddress("https://example.com/Kotlin_(island)"),
        )
    }

    @Test
    fun favoritesComeFirstThenNewestFirst() {
        val bookmarks = listOf(
            bookmark(1, favorite = true),
            bookmark(2),
            bookmark(3, favorite = true),
            bookmark(4),
        )
        assertEquals(listOf(3L, 1L, 4L, 2L), shownBookmarks(bookmarks, "").map { it.id })
    }

    @Test
    fun searchLooksInTitleAndAddressWhateverTheCase() {
        val bookmarks = listOf(
            bookmark(1, title = "Kotlin"),
            bookmark(2, address = "https://KOTLINLANG.org"),
            bookmark(3, title = "Gradle"),
        )
        assertEquals(listOf(2L, 1L), shownBookmarks(bookmarks, "kOtLin").map { it.id })
        assertEquals(listOf(3L), shownBookmarks(bookmarks, "RADL").map { it.id })
        assertEquals(emptyList<Bookmark>(), shownBookmarks(bookmarks, "maven"))
    }

    @Test
    fun searchKeepsTheOrder() {
        val bookmarks = listOf(
            bookmark(1, title = "Site a", favorite = true),
            bookmark(2, title = "Site b"),
            bookmark(3, title = "Other", favorite = true),
            bookmark(4, title = "Site c"),
        )
        assertEquals(listOf(1L, 4L, 2L), shownBookmarks(bookmarks, "site").map { it.id })
    }

    @Test
    fun blankSearchShowsAllBookmarks() {
        val bookmarks = listOf(bookmark(1, title = "One"), bookmark(2, title = "Two"))
        assertEquals(listOf(2L, 1L), shownBookmarks(bookmarks, "   ").map { it.id })
    }

    @Test
    fun addressIsTheSameWhateverTheCaseOfSchemeAndHost() {
        assertTrue(isSameAddress("https://example.com/a", "HTTPS://Example.COM/a"))
        assertTrue(isSameAddress("http://example.com:80?q=a", "Http://EXAMPLE.com:80?q=a"))
        assertTrue(isSameAddress("https://Me@example.com", "https://Me@EXAMPLE.com"))
    }

    @Test
    fun addressIsTheSameWithSlashAtTheEnd() {
        assertTrue(isSameAddress("https://example.com", "https://example.com/"))
        assertTrue(isSameAddress("https://example.com/a/", "https://example.com/a"))
    }

    @Test
    fun otherDifferencesMakeAnotherAddress() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com/A"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://example.com#a", "https://example.com#A"))
        assertFalse(isSameAddress("https://me@example.com", "https://Me@example.com"))
        assertFalse(isSameAddress("https://example.com/a", "https://example.com//a"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun newAddressIsAdded() {
        assertEquals(
            Saving("New", "https://example.com/new", favorite = false, replaced = emptyList()),
            savingOf(
                Draft("New", "https://example.com/new"),
                listOf(bookmark(1, address = "https://example.com/old", favorite = true)),
            ),
        )
    }

    @Test
    fun addressAlreadySavedOnlyGetsNewTitle() {
        val saved = bookmark(1, title = "Old", address = "https://example.com/a", favorite = true)
        val other = bookmark(2, address = "https://example.com/b")
        assertEquals(
            Saving("New", "https://example.com/a", favorite = true, replaced = listOf(saved)),
            savingOf(Draft("New", "https://EXAMPLE.com/a/"), listOf(saved, other)),
        )
        assertFalse(savingOf(Draft("New", "https://example.com/b"), listOf(saved, other)).favorite)
    }

    @Test
    fun addressSavedSeveralTimesBecomesSingle() {
        val bookmarks = listOf(
            bookmark(1, address = "https://example.com", favorite = true),
            bookmark(2, address = "https://example.com/"),
        )
        assertEquals(
            Saving("New", "https://example.com/", favorite = true, replaced = bookmarks),
            savingOf(Draft("New", "https://example.com"), bookmarks),
        )
    }

    @Test
    fun undoReplacesSameAddressSavedSinceTheDeletion() {
        val deleted = bookmark(1, address = "https://example.com/a")
        val other = bookmark(2, address = "https://example.com/b")
        val deletion = deletionOf(deleted, listOf(deleted, other))
        val savedAgain = bookmark(3, address = "https://EXAMPLE.com/a/")
        val savedSince = bookmark(4, address = "https://example.com/c")

        assertEquals(listOf(savedAgain), replacedByUndo(deletion, listOf(other, savedAgain, savedSince)))
    }

    @Test
    fun undoKeepsSameAddressAlreadyThereBeforeTheDeletion() {
        val deleted = bookmark(1, address = "https://example.com")
        val duplicate = bookmark(2, address = "https://example.com/")
        val deletion = deletionOf(deleted, listOf(deleted, duplicate))

        assertEquals(emptyList<Bookmark>(), replacedByUndo(deletion, listOf(duplicate)))
    }

    private fun bookmark(
        id: Long,
        title: String = "Title",
        address: String = "https://example.com",
        favorite: Boolean = false,
    ) = Bookmark(id, title, address, favorite)
}
