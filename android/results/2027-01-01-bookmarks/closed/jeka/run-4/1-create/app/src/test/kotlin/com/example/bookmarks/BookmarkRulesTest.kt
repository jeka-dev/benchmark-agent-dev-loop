package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressWithSchemeAndOneMoreCharacterIsValid() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
    }

    @Test
    fun addressWithoutSchemeOrWithNothingAfterItIsInvalid() {
        listOf("", "http://", "https://", "example.com", "ftp://example.com", "see http://example.com")
            .forEach { assertFalse(it, isValidAddress(it)) }
    }

    @Test
    fun addressWithSpaceIsInvalid() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https:// "))
    }

    @Test
    fun savedBookmarkHasNoLeadingNorTrailingSpaces() {
        assertEquals(
            BookmarkDraft("My site", "https://example.com"),
            BookmarkDraft("  My site ", " https://example.com  ").normalizedOrNull(),
        )
    }

    @Test
    fun bookmarkWithBlankTitleOrInvalidAddressIsRejected() {
        assertNull(BookmarkDraft("", "https://example.com").normalizedOrNull())
        assertNull(BookmarkDraft("   ", "https://example.com").normalizedOrNull())
        assertNull(BookmarkDraft("My site", "example.com").normalizedOrNull())
        assertNull(BookmarkDraft("My site", "https:// ").normalizedOrNull())
    }

    @Test
    fun sharedTextGivesItsFirstAddressAndItsSubject() {
        assertEquals(
            BookmarkDraft("Kotlin", "https://kotlinlang.org/docs"),
            draftFromSharedText("Read http:// this\nhttps://kotlinlang.org/docs then http://b.org", " Kotlin "),
        )
    }

    @Test
    fun sharedTextWithoutAddressNorSubjectGivesEmptyFields() {
        assertEquals(BookmarkDraft("", ""), draftFromSharedText("Hello", null))
        assertEquals(BookmarkDraft("", ""), draftFromSharedText(null, null))
    }

    @Test
    fun punctuationAroundSharedAddressIsLeftOut() {
        fun addressIn(text: String) = draftFromSharedText(text, null).address

        assertEquals("https://example.com/a", addressIn("Look (at https://example.com/a)."))
        assertEquals("https://example.com/a", addressIn("<https://example.com/a>"))
        assertEquals("https://example.com/a?b=1,2", addressIn("https://example.com/a?b=1,2, or nothing"))
        assertEquals("https://example.com/A_(b)", addressIn("https://example.com/A_(b)"))
    }
}
