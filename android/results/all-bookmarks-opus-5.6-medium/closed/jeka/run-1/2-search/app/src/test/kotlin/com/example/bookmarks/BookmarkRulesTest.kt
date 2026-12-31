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
        assertTrue(isValidAddress("https://example.com/a?b=c#d"))
        listOf("", "http://", "https://", "example.com", "ftp://example.com", "see https://example.com").forEach {
            assertFalse(it, isValidAddress(it))
        }
    }

    @Test
    fun `an address has no space`() {
        listOf("https://exam ple.com", "https:// ", "https://a\tb", "https://a\nb", "https://a\u00A0b").forEach {
            assertFalse(it, isValidAddress(it))
        }
    }

    @Test
    fun `a bookmark is kept without its leading and trailing spaces`() {
        val bookmark = emptyList<Bookmark>().withDraft(Draft("  My site ", " https://example.com  "))!!.single()
        assertEquals("My site", bookmark.title)
        assertEquals("https://example.com", bookmark.address)
    }

    @Test
    fun `a blank title or an invalid address adds nothing`() {
        assertNull(emptyList<Bookmark>().withDraft(Draft("  ", "https://example.com")))
        assertNull(emptyList<Bookmark>().withDraft(Draft("My site", "example.com")))
    }

    @Test
    fun `the newest bookmark is the first, and identical ones are distinct`() {
        val draft = Draft("Same", "https://example.com")
        val bookmarks = listOf(Bookmark(1, "Old", "https://old.com")).withDraft(draft)!!.withDraft(draft)!!
        assertEquals(listOf("Same", "Same", "Old"), bookmarks.map { it.title })
        assertEquals(3, bookmarks.distinctBy { it.id }.size)
    }

    private val kotlin = Bookmark(3, "Kotlin", "https://kotlinlang.org")
    private val news = Bookmark(2, "News", "https://example.com/Daily")
    private val android = Bookmark(1, "Android", "https://developer.android.com/kotlin")
    private val all = listOf(kotlin, news, android)

    @Test
    fun `the search looks in the titles and the addresses, whatever the case`() {
        assertEquals(listOf(kotlin, android), all.shown("KOTLIN"))
        assertEquals(listOf(news), all.shown("daily"))
        assertEquals(listOf(news), all.shown("new"))
        assertEquals(emptyList<Bookmark>(), all.shown("nothing"))
    }

    @Test
    fun `a blank search shows all the bookmarks`() {
        assertEquals(all, all.shown(""))
        assertEquals(all, all.shown("  "))
    }

    @Test
    fun `the favorites come first, the newest first in both groups`() {
        val bookmarks = all.withFavoriteToggled(1).withFavoriteToggled(2)
        assertEquals(listOf(2L, 1L, 3L), bookmarks.shown("").map { it.id })
        assertEquals(listOf(1L, 3L), bookmarks.shown("kotlin").map { it.id })

        val added = bookmarks.withDraft(Draft("New", "https://new.com"))!!
        assertEquals(listOf(2L, 1L, 4L, 3L), added.shown("").map { it.id })
    }

    @Test
    fun `a favorite becomes an ordinary bookmark again, at its former place`() {
        val favorite = all.withFavoriteToggled(1)
        assertEquals(listOf(false, false, true), favorite.map { it.favorite })
        assertEquals(all, favorite.withFavoriteToggled(1).shown(""))
    }

    @Test
    fun `a shared text gives its first address, and its subject`() {
        assertEquals(
            Draft("Subject", "https://one.com/a"),
            draftFromSharedText("Look at https://one.com/a and http://two.com", "Subject"),
        )
        assertEquals(Draft("", "http://two.com"), draftFromSharedText("http://two.com", null))
        assertEquals(Draft("Subject", ""), draftFromSharedText("no address, http:// neither", "Subject"))
        assertEquals(Draft("", ""), draftFromSharedText(null, null))
    }

    @Test
    fun `the punctuation around a shared address is left out`() {
        assertEquals("https://a.com/b", firstWebAddress("Read https://a.com/b."))
        assertEquals("https://a.com/b", firstWebAddress("(see https://a.com/b)."))
        assertEquals("https://a.com/b", firstWebAddress("<https://a.com/b>"))
        assertEquals("https://a.com/b_(c)", firstWebAddress("https://a.com/b_(c), then"))
        assertEquals("https://a.com/?q=1", firstWebAddress("line\nhttps://a.com/?q=1\nline"))
    }
}
