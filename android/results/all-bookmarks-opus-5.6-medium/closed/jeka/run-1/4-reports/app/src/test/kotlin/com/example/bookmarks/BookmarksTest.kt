package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookmarksTest {

    private val c = Bookmark(3, "C", "https://c.com")
    private val b = Bookmark(2, "B", "https://b.com", favorite = true)
    private val a = Bookmark(1, "A", "https://a.com")
    private val bookmarks = Bookmarks(listOf(c, b, a))

    @Test
    fun `a deleted bookmark comes back at the same place, still a favorite`() {
        val deleted = bookmarks.delete(2)
        assertEquals(listOf(c, a), deleted.kept)
        assertEquals(listOf(c, b, a), deleted.undoLastDeletion().kept)
    }

    @Test
    fun `several deletions are undone from the last one`() {
        val deleted = bookmarks.delete(3).delete(1)
        assertEquals(listOf(c, b, a).minus(c), deleted.undoLastDeletion().kept)
        assertEquals(listOf(c, b, a), deleted.undoLastDeletion().undoLastDeletion().kept)
    }

    @Test
    fun `what is done after a deletion is kept by undo`() {
        val changed = bookmarks.delete(3).save(Draft("D", "https://d.com"))!!.save(Draft("A2", "https://a.com"))!!
            .toggleFavorite(2).undoLastDeletion()
        assertEquals(listOf("A2", "D", "C", "B"), changed.kept.map { it.title })
        assertEquals(4, changed.kept.distinctBy { it.id }.size)
        assertEquals(emptyList<Bookmark>(), changed.kept.filter { it.favorite })
    }

    @Test
    fun `saving a deleted address makes a new bookmark, and its deletion can't be undone`() {
        val saved = bookmarks.delete(3).delete(2).save(Draft("New", "https://B.com/"))!!
        assertEquals(listOf("New", "A"), saved.kept.map { it.title })
        assertEquals(false, saved.kept.first().favorite)
        assertEquals(listOf("New", "C", "A"), saved.undoLastDeletion().kept.map { it.title })
    }

    @Test
    fun `an invalid draft changes nothing`() {
        assertNull(bookmarks.delete(3).save(Draft("C", "c.com")))
    }

    @Test
    fun `a forgotten bookmark does not come back`() {
        assertEquals(listOf(c, a), bookmarks.delete(2).forgetDeleted().undoLastDeletion().kept)
    }
}
