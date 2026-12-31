package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UndoableBookmarksTest {

    private val c = Bookmark(3, "C", "https://c.example.com")
    private val b = Bookmark(2, "B", "https://b.example.com", favorite = true)
    private val a = Bookmark(1, "A", "https://a.example.com")
    private val bookmarks = UndoableBookmarks(listOf(c, b, a))

    @Test
    fun `only the deleted bookmark is removed, even among identical ones`() {
        assertEquals(listOf(a), UndoableBookmarks(listOf(a.copy(id = 2), a)).delete(2).kept)
    }

    @Test
    fun `undo brings the bookmark back at the same place, still a favorite`() {
        val deleted = bookmarks.delete(b.id)
        assertEquals(listOf(c, a), deleted.kept)
        assertEquals(bookmarks, deleted.undo())
    }

    @Test
    fun `undo finds the place again when the list has changed`() {
        val changed = bookmarks.delete(b.id).plus("D", "https://d.example.com")!!.plus("A2", a.address)!!
        assertEquals(listOf("A2", "D", "C", "B"), changed.undo().kept.map { it.title })
    }

    @Test
    fun `several deletions are undone from the last one`() {
        val deleted = bookmarks.delete(c.id).delete(a.id)
        assertEquals(listOf(b, a), deleted.undo().kept)
        assertEquals(bookmarks, deleted.undo().undo())
    }

    @Test
    fun `a forgotten deletion does not come back`() {
        assertEquals(listOf(c, a), bookmarks.delete(b.id).forgetDeletions().undo().kept)
    }

    @Test
    fun `an address saved again after its deletion is there once, as a new bookmark`() {
        val saved = bookmarks.delete(a.id).delete(b.id).plus("New", "https://B.example.com/")!!
        assertEquals(listOf(a.id), saved.deletions)
        assertEquals(listOf("New" to false, "C" to false, "A" to false), saved.undo().kept.map { it.title to it.favorite })
    }

    @Test
    fun `a bookmark that is not valid is not added`() {
        assertNull(bookmarks.plus("Title", "x"))
        assertNull(bookmarks.plus(" ", "https://example.com"))
    }
}
