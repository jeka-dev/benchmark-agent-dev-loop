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
}
