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
        assertTrue(isValidAddress("HTTPS://Example.com"))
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
    fun `the newest bookmark is the first`() {
        val bookmarks = listOf(Bookmark(1, "Old", "https://old.com"))
            .withDraft(Draft("Same title", "https://a.com"))!!
            .withDraft(Draft("Same title", "https://b.com"))!!
        assertEquals(listOf("https://b.com", "https://a.com", "https://old.com"), bookmarks.map { it.address })
        assertEquals(3, bookmarks.distinctBy { it.id }.size)
    }

    @Test
    fun `two addresses are the same whatever the case of http and of the host, and the final slash`() {
        listOf("https://example.com/Path", "HTTPS://example.com/Path", "https://EXAMPLE.com/Path/").forEach {
            assertTrue(it, isSameAddress("https://example.com/Path", it))
        }
        assertTrue(isSameAddress("http://Example.com:8080/", "HTTP://example.com:8080"))
        assertTrue(isSameAddress("https://Example.com?q=A", "https://example.com?q=A"))
        assertTrue(isSameAddress("https://Me@Example.com", "https://Me@example.com"))
    }

    @Test
    fun `any other difference makes another address`() {
        listOf(
            "http://example.com/Path", "https://example.com/path", "https://www.example.com/Path",
            "https://example.com/Path?q=a", "https://example.com/Path#a", "https://example.com",
        ).forEach {
            assertFalse(it, isSameAddress("https://example.com/Path", it))
        }
        assertFalse(isSameAddress("https://example.com?q=A", "https://example.com?q=a"))
        assertFalse(isSameAddress("https://Me@example.com", "https://me@example.com"))
    }

    @Test
    fun `an address already saved takes the new title, becomes the newest, and stays a favorite`() {
        val updated = all.withFavoriteToggled(1).withDraft(Draft("New", "https://Developer.android.com/kotlin/"))!!
        assertEquals(listOf(android.copy(title = "New", favorite = true), kotlin, news), updated)
        assertEquals(listOf(news.copy(title = "New"), kotlin, android), all.withDraft(Draft("New", news.address)))
        assertNull(all.withDraft(Draft(" ", news.address)))
    }

    @Test
    fun `an address saved many times by a former version becomes a single bookmark`() {
        val old = listOf(Bookmark(3, "C", "https://a.com"), kotlin.copy(id = 2), Bookmark(1, "A", "https://a.com/", true))
        assertEquals(
            listOf(Bookmark(3, "New", "https://a.com", true), kotlin.copy(id = 2)),
            old.withDraft(Draft("New", "https://a.com")),
        )
    }

    @Test
    fun `a link gives its two parameters, decoded`() {
        assertEquals(
            Draft("Été & co", "https://a.com/?x=1&y=2#z"),
            draftFromLink("bookmarks://add?title=%C3%89t%C3%A9%20%26+co&url=https%3A%2F%2Fa.com%2F%3Fx%3D1%26y%3D2%23z"),
        )
        assertEquals(Draft("A", "https://a.com/?x=1"), draftFromLink("bookmarks://add?url=https://a.com/?x=1&title=A"))
        assertEquals(Draft("100% sure", ""), draftFromLink("bookmarks://add?title=100% sure"))
    }

    @Test
    fun `a parameter missing from a link is empty`() {
        assertEquals(Draft("", "https://a.com"), draftFromLink("bookmarks://add?url=https%3A%2F%2Fa.com"))
        assertEquals(Draft("A", ""), draftFromLink("bookmarks://add?title=A&url="))
        assertEquals(Draft("", ""), draftFromLink("bookmarks://add"))
        assertNull(draftFromLink("bookmarks://remove?title=A"))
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
        assertEquals(Draft("", "HTTP://Two.com"), draftFromSharedText("HTTP://Two.com", null))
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
