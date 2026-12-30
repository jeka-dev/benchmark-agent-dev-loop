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
        listOf("", "example.com", "ftp://example.com", "https:/example.com", "see https://example.com").forEach {
            assertFalse(it, isValidAddress(it))
        }
    }

    @Test
    fun addressHasAtLeastOneCharacterAfterTheScheme() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
        assertNull(validBookmark("Title", "https://  "))
    }

    @Test
    fun addressHasNoSpace() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// example.com"))
    }

    @Test
    fun bookmarkIsKeptWithoutLeadingAndTrailingSpaces() {
        assertEquals(
            Draft("My title", "https://example.com"),
            validBookmark("  My title ", " https://example.com  "),
        )
    }

    @Test
    fun blankTitleIsInvalid() {
        assertNull(validBookmark("", "https://example.com"))
        assertNull(validBookmark("   ", "https://example.com"))
    }

    @Test
    fun sharedTextGivesItsFirstWebAddressAndItsSubject() {
        assertEquals(
            Draft("Kotlin", "https://kotlinlang.org/docs"),
            draftOfSharedText("Read https://kotlinlang.org/docs\nor http://example.com", "Kotlin"),
        )
    }

    @Test
    fun sharedTextMayHaveNoSubjectAndNoAddress() {
        assertEquals(Draft("", "http://example.com"), draftOfSharedText("http://example.com", null))
        assertEquals(Draft("Hello", ""), draftOfSharedText("No address, not even https://", "Hello"))
        assertEquals(Draft("", ""), draftOfSharedText(null, null))
    }

    @Test
    fun punctuationAroundTheSharedAddressIsLeftOut() {
        assertEquals("https://example.com", firstWebAddress("Look at https://example.com."))
        assertEquals("https://example.com/a", firstWebAddress("It is here (https://example.com/a), I think"))
        assertEquals("https://example.com/", firstWebAddress("<https://example.com/>"))
        assertEquals("https://example.com/a_(b)", firstWebAddress("https://example.com/a_(b)"))
    }

    private val kotlin = Bookmark(1, "Kotlin", "https://kotlinlang.org")
    private val android = Bookmark(2, "Android", "https://developer.android.com/Compose", favorite = true)
    private val news = Bookmark(3, "News", "https://example.com/kotlin")
    private val jeka = Bookmark(4, "JeKa", "https://jeka.dev", favorite = true)
    private val all = listOf(news, kotlin, jeka, android)

    @Test
    fun favoritesComeFirstAndTheNewestFirstInBothGroups() {
        assertEquals(listOf(jeka, android, news, kotlin), visibleBookmarks(all, ""))
        assertEquals(listOf(news, kotlin), visibleBookmarks(listOf(kotlin, news), ""))
    }

    @Test
    fun blankSearchShowsAllTheBookmarks() {
        assertEquals(visibleBookmarks(all, ""), visibleBookmarks(all, "   "))
    }

    @Test
    fun searchLooksInTheTitleAndTheAddressWhateverTheCase() {
        assertEquals(listOf(news, kotlin), visibleBookmarks(all, "KOTLIN"))
        assertEquals(listOf(android), visibleBookmarks(all, "compose"))
        assertEquals(emptyList<Bookmark>(), visibleBookmarks(all, "nothing like this"))
    }

    @Test
    fun searchKeepsTheOrder() {
        assertEquals(listOf(jeka, android, news, kotlin), visibleBookmarks(all, "https://"))
    }

    @Test
    fun linkGivesItsDecodedParameters() {
        assertEquals(
            Draft("Kotlin & Compose é", "https://example.com/a?b=1&c=2#d"),
            draftOfLink("title=Kotlin%20%26+Compose%20%C3%A9&url=https%3A%2F%2Fexample.com%2Fa%3Fb%3D1%26c%3D2%23d"),
        )
        assertEquals(Draft("100%", "https://example.com/?a=b"), draftOfLink("url=https://example.com/?a=b&title=100%"))
    }

    @Test
    fun missingParameterOfTheLinkLeavesItsFieldEmpty() {
        assertEquals(Draft("Kotlin", ""), draftOfLink("title=Kotlin"))
        assertEquals(Draft("", "https://example.com"), draftOfLink("url=https://example.com&other=1"))
        assertEquals(Draft("", ""), draftOfLink("title&url="))
        assertEquals(Draft("", ""), draftOfLink(null))
    }

    @Test
    fun addressIsTheSameWhateverTheCaseOfTheSchemeAndHostAndTheFinalSlash() {
        assertTrue(isValidAddress("HTTPS://Example.com"))
        assertTrue(isSameAddress("https://example.com", "HTTPS://Example.COM/"))
        assertTrue(isSameAddress("http://example.com:80/Path/", "http://EXAMPLE.com:80/Path"))
        assertTrue(isSameAddress("https://example.com?q=A", "https://EXAMPLE.com?q=A"))
    }

    @Test
    fun addressIsAnotherOneWhenAnythingElseDiffers() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/path", "https://example.com/Path"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://me@example.com", "https://ME@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun savingAnAddressAgainOnlyReplacesTheTitle() {
        val draft = Draft("New title", "https://JEKA.dev/")
        assertEquals(Bookmark(0, "New title", "https://JEKA.dev/"), bookmarkToSave(draft, emptyList()))
        assertEquals(
            Bookmark(0, "New title", "https://jeka.dev", favorite = true),
            bookmarkToSave(draft, listOf(jeka)),
        )
        assertFalse(bookmarkToSave(draft, listOf(jeka.copy(favorite = false))).favorite)
    }

    @Test
    fun undoReplacesTheSameAddressSavedSinceTheDeletion() {
        val savedAgain = Bookmark(5, "Again", "https://JEKA.dev/")
        val savedSince = Bookmark(6, "Other", "https://example.com/other")
        assertEquals(
            listOf(savedAgain),
            replacedByUndo(Deletion(jeka, newestId = 4), listOf(savedSince, savedAgain, news, kotlin)),
        )
    }

    @Test
    fun undoKeepsTheDuplicatesOfTheFirstVersions() {
        val older = Bookmark(1, "Older", "https://example.com")
        val newer = Bookmark(3, "Newer", "https://example.com")
        val deleted = Bookmark(2, "Deleted", "https://example.com")
        assertEquals(emptyList<Bookmark>(), replacedByUndo(Deletion(deleted, newestId = 3), listOf(newer, older)))
    }
}
