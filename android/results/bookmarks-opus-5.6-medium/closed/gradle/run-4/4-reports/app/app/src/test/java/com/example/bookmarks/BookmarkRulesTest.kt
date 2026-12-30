package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressNeedsAWebSchemeFollowedBySomething() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))

        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun addressHasNoSpace() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// "))
        assertFalse(isValidAddress("https://example.com/a\tb"))
    }

    @Test
    fun bookmarkIsTrimmed() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com"),
            validateBookmark("  My site ", " https://example.com\n"),
        )
    }

    @Test
    fun bookmarkNeedsATitleAndAValidAddress() {
        assertNull(validateBookmark("", "https://example.com"))
        assertNull(validateBookmark("   ", "https://example.com"))
        assertNull(validateBookmark("My site", "example.com"))
        assertNull(validateBookmark("My site", " https:// "))
    }

    @Test
    fun firstAddressOfATextIsFound() {
        assertEquals("https://a.example", findFirstAddress("https://a.example"))
        assertEquals(
            "http://a.example/x?y=1",
            findFirstAddress("Read this:\nhttp://a.example/x?y=1 and https://b.example"),
        )
        assertEquals("https://a.example", findFirstAddress("http:// then https://a.example"))
    }

    @Test
    fun textWithoutAddressGivesNone() {
        assertNull(findFirstAddress(""))
        assertNull(findFirstAddress("nothing at example.com"))
        assertNull(findFirstAddress("only https://"))
    }

    @Test
    fun punctuationAroundAnAddressIsLeftOut() {
        assertEquals("https://a.example/x", findFirstAddress("Look at https://a.example/x."))
        assertEquals("https://a.example/", findFirstAddress("A site (https://a.example/), good"))
        assertEquals("https://a.example", findFirstAddress("<https://a.example>"))
        assertEquals(
            "https://a.example/Kotlin_(language)",
            findFirstAddress("https://a.example/Kotlin_(language)"),
        )
    }

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val android = Bookmark(2, "Android", "https://developer.android.com/Guide")
    private val compose = Bookmark(3, "Jetpack Compose", "https://developer.android.com/compose")

    @Test
    fun newestBookmarksComeFirst() {
        assertEquals(
            listOf(compose, android, kotlin),
            bookmarksToShow(listOf(kotlin, compose, android), search = ""),
        )
    }

    @Test
    fun favoritesComeBeforeTheOthersAndTheNewestFirstInBothGroups() {
        val news = Bookmark(4, "News", "https://news.example")
        val oldFavorite = kotlin.copy(isFavorite = true)
        val newFavorite = compose.copy(isFavorite = true)

        assertEquals(
            listOf(newFavorite, oldFavorite, news, android),
            bookmarksToShow(listOf(oldFavorite, android, newFavorite, news), search = ""),
        )
    }

    @Test
    fun searchLooksInTitlesAndAddressesWhateverTheCase() {
        val all = listOf(kotlin, android, compose)

        assertEquals(listOf(compose), bookmarksToShow(all, "JETPACK"))
        assertEquals(listOf(android), bookmarksToShow(all, "guide"))
        assertEquals(listOf(compose, android), bookmarksToShow(all, "android"))
        assertEquals(emptyList<Bookmark>(), bookmarksToShow(all, "python"))
    }

    @Test
    fun blankSearchShowsEverything() {
        assertEquals(listOf(android, kotlin), bookmarksToShow(listOf(kotlin, android), "  "))
    }

    @Test
    fun searchKeepsTheFavoritesFirst() {
        val favorite = android.copy(isFavorite = true)

        assertEquals(
            listOf(favorite, compose),
            bookmarksToShow(listOf(kotlin, favorite, compose), "developer"),
        )
    }

    @Test
    fun schemeIsAcceptedWhateverItsCase() {
        assertTrue(isValidAddress("HTTP://example.com"))
        assertTrue(isValidAddress("Https://example.com"))
        assertFalse(isValidAddress("HTTPS://"))
        assertEquals("HTTPS://a.example", findFirstAddress("See HTTPS://a.example"))
    }

    @Test
    fun sameAddressWhateverTheCaseOfSchemeAndHostAndTheFinalSlash() {
        assertTrue(isSameAddress("http://a.example", "http://a.example"))
        assertTrue(isSameAddress("HTTP://a.example", "http://a.example"))
        assertTrue(isSameAddress("https://A.Example:8080/x", "https://a.example:8080/x"))
        assertTrue(isSameAddress("https://A.Example?q=1", "https://a.example?q=1"))
        assertTrue(isSameAddress("https://a.example/", "https://a.example"))
        assertTrue(isSameAddress("https://a.example/x/", "https://a.example/x"))
        assertTrue(isSameAddress("HTTPS://A.EXAMPLE/x/", "https://a.example/x"))
    }

    @Test
    fun anyOtherDifferenceMakesAnotherAddress() {
        assertFalse(isSameAddress("http://a.example", "https://a.example"))
        assertFalse(isSameAddress("https://a.example", "https://www.a.example"))
        assertFalse(isSameAddress("https://a.example/Page", "https://a.example/page"))
        assertFalse(isSameAddress("https://a.example?q=A", "https://a.example?q=a"))
        assertFalse(isSameAddress("https://a.example#A", "https://a.example#a"))
        assertFalse(isSameAddress("https://User@a.example", "https://user@a.example"))
        assertFalse(isSameAddress("https://a.example/@X", "https://a.example/@x"))
    }

    @Test
    fun newAddressIsSavedAsAnOrdinaryBookmark() {
        val draft = BookmarkDraft("Title", "https://a.example")

        assertEquals(draft, replaceSaved(emptyList(), draft))
    }

    @Test
    fun savedAddressOnlyChangesItsTitle() {
        val draft = BookmarkDraft("New", "https://A.example/")
        val saved = Bookmark(1, "Old", "https://a.example")

        assertEquals(
            BookmarkDraft("New", "https://a.example", isFavorite = false),
            replaceSaved(listOf(saved), draft),
        )
        assertEquals(
            BookmarkDraft("New", "https://a.example", isFavorite = true),
            replaceSaved(listOf(saved.copy(isFavorite = true)), draft),
        )
    }

    @Test
    fun duplicatesOfAPreviousVersionBecomeOneBookmark() {
        val duplicates = listOf(
            Bookmark(1, "First", "https://a.example/", isFavorite = true),
            Bookmark(2, "Second", "https://a.example"),
        )

        assertEquals(
            BookmarkDraft("New", "https://a.example", isFavorite = true),
            replaceSaved(duplicates, BookmarkDraft("New", "https://A.example")),
        )
    }

    @Test
    fun undoKeepsTheBookmarksOfOtherAddresses() {
        val deletion = Deletion(android, newestId = 3)
        val since = Bookmark(4, "News", "https://news.example")

        assertEquals(emptyList<Bookmark>(), replacedByUndo(listOf(kotlin, compose, since), deletion))
    }

    @Test
    fun undoReplacesTheBookmarkSavedSinceWithTheSameAddress() {
        val deletion = Deletion(kotlin, newestId = 3)
        val since = Bookmark(4, "Kotlin again", "HTTPS://KotlinLang.org/")

        assertEquals(listOf(since), replacedByUndo(listOf(android, compose, since), deletion))
    }

    @Test
    fun undoKeepsTheDuplicatesOfAPreviousVersion() {
        val duplicate = Bookmark(2, "Duplicate", "https://kotlinlang.org/")

        assertEquals(
            emptyList<Bookmark>(),
            replacedByUndo(listOf(duplicate, compose), Deletion(kotlin, newestId = 3)),
        )
    }
}
