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

    @Test
    fun favoritesComeFirstThenTheNewestFirst() {
        val bookmarks = listOf(bookmark(1), bookmark(2, favorite = true), bookmark(3), bookmark(4, favorite = true))

        assertEquals(listOf(4L, 2L, 3L, 1L), bookmarks.toShow("").map { it.id })
    }

    @Test
    fun searchLooksInTitleAndAddressWhateverTheCase() {
        val bookmarks = listOf(
            bookmark(1, title = "Kotlin docs"),
            bookmark(2, title = "Language", address = "https://KOTLINLANG.org"),
            bookmark(3, title = "Other"),
        )

        assertEquals(listOf(2L, 1L), bookmarks.toShow("kOtLiN").map { it.id })
        assertEquals(listOf(1L), bookmarks.toShow("n d").map { it.id })
        assertEquals(emptyList<Bookmark>(), bookmarks.toShow("k.*n"))
    }

    @Test
    fun searchKeepsTheOrder() {
        val bookmarks = listOf(bookmark(1, favorite = true), bookmark(2), bookmark(3), bookmark(4, title = "Other"))

        assertEquals(listOf(1L, 3L, 2L), bookmarks.toShow("site").map { it.id })
    }

    @Test
    fun blankSearchShowsEverything() {
        assertEquals(listOf(2L, 1L), listOf(bookmark(1), bookmark(2)).toShow("   ").map { it.id })
    }

    @Test
    fun caseOfSchemeDoesNotMatter() {
        assertTrue(isValidAddress("HTTPS://example.com"))
        assertFalse(isValidAddress("HTTP://"))
        assertEquals("Http://example.com", draftFromSharedText("See Http://example.com", null).address)
    }

    @Test
    fun linkGivesItsDecodedParameters() {
        assertEquals(
            BookmarkDraft("Été & co + 1", "https://example.com/?a=1&b=2#top"),
            draftFromLink(
                "bookmarks://add?title=%C3%89t%C3%A9+%26%20co%20%2B%201&url=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D2%23top"
            ),
        )
        assertEquals(
            BookmarkDraft("100%", "https://example.com/?a=1"),
            draftFromLink("bookmarks://add?url=https://example.com/?a=1&title=100%"),
        )
    }

    @Test
    fun parameterMissingInLinkGivesAnEmptyField() {
        assertEquals(BookmarkDraft("", "http://a"), draftFromLink("bookmarks://add?url=http://a"))
        assertEquals(BookmarkDraft("A", ""), draftFromLink("bookmarks://add?title=A"))
        assertEquals(BookmarkDraft("", ""), draftFromLink("bookmarks://add?title&url="))
        assertEquals(BookmarkDraft("", ""), draftFromLink("bookmarks://add"))
    }

    @Test
    fun sameAddressWhateverTheCaseOfSchemeAndHostAndTheFinalSlash() {
        assertTrue(isSameAddress("https://example.com", "HTTPS://Example.COM/"))
        assertTrue(isSameAddress("https://example.com:80/Path?q=A", "https://EXAMPLE.com:80/Path?q=A"))
        assertTrue(isSameAddress("https://example.com/path/", "https://example.com/path"))
    }

    @Test
    fun otherDifferencesMakeAnotherAddress() {
        assertFalse(isSameAddress("http://example.com", "https://example.com"))
        assertFalse(isSameAddress("https://example.com/path", "https://example.com/Path"))
        assertFalse(isSameAddress("https://example.com?q=a", "https://example.com?q=A"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
        assertFalse(isSameAddress("https://example.com", "https://www.example.com"))
    }

    @Test
    fun savingAnAddressAgainOnlyReplacesTheTitle() {
        val draft = BookmarkDraft("New", "https://EXAMPLE.com/")

        assertEquals(Bookmark(title = "New", address = "https://EXAMPLE.com/"), draft.toBookmark(emptyList()))
        assertEquals(
            Bookmark(title = "New", address = "https://example.com", favorite = true),
            draft.toBookmark(listOf(bookmark(1, favorite = true))),
        )
        assertFalse(draft.toBookmark(listOf(bookmark(1))).favorite)
    }

    @Test
    fun savingAnAddressThatHasSeveralBookmarksKeepsTheFavorite() {
        val replaced = listOf(bookmark(1, favorite = true), bookmark(2, address = "https://example.com/"))

        assertEquals(
            Bookmark(title = "New", address = "https://example.com/", favorite = true),
            BookmarkDraft("New", "https://example.com").toBookmark(replaced),
        )
    }

    @Test
    fun undoneDeletionReplacesTheSameAddressSavedSince() {
        val deletion = Deletion(bookmark(2), newestId = 5)

        assertTrue(deletion.replacesWhenUndone(bookmark(6, address = "https://EXAMPLE.com/")))
        assertFalse(deletion.replacesWhenUndone(bookmark(6, address = "https://example.com/other")))
    }

    @Test
    fun undoneDeletionKeepsTheSameAddressAlreadyInTheList() {
        val deletion = Deletion(bookmark(2), newestId = 5)

        assertFalse(deletion.replacesWhenUndone(bookmark(1)))
        assertFalse(deletion.replacesWhenUndone(bookmark(5)))
    }

    private fun bookmark(
        id: Long,
        title: String = "Site",
        address: String = "https://example.com",
        favorite: Boolean = false,
    ) = Bookmark(id, title, address, favorite)
}
