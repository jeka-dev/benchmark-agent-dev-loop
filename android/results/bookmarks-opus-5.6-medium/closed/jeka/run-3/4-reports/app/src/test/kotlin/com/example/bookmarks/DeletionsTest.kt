package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeletionsTest {

    private val first = Bookmark(id = 1, title = "First", address = "https://first.com", favorite = true)
    private val second = Bookmark(id = 2, title = "Second", address = "https://second.com")

    @Test
    fun `there is nothing to undo at first`() {
        assertNull(Deletions().last)
        assertNull(Deletions().withoutLast().last)
    }

    @Test
    fun `the deletions are undone from the last one to the first one`() {
        val deletions = Deletions() + second + first
        assertEquals(first, deletions.last)
        assertEquals(second, deletions.withoutLast().last)
        assertNull(deletions.withoutLast().withoutLast().last)
    }

    @Test
    fun `a deletion cannot be undone once its address is saved again`() {
        val deletions = Deletions() + first + second
        assertEquals(first, deletions.afterSaving(Bookmark(title = "New", address = "HTTPS://Second.com/")).last)
        assertEquals(deletions, deletions.afterSaving(Bookmark(title = "New", address = "https://other.com")))
    }

    @Test
    fun `a bookmark brought back has the same place in the list`() {
        val list = listOf(first, Bookmark(id = 3, title = "Third", address = "https://third.com"), second)
        val undone = (Deletions() + first).last!!
        assertEquals(list, bookmarksToShow(list - first + undone, ""))
    }
}
