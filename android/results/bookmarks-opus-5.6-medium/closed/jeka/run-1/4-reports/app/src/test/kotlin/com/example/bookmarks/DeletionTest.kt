package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Test

class DeletionTest {

    private val a = Bookmark(id = 1, title = "A", address = "https://a.com", favorite = true)
    private val b = Bookmark(id = 2, title = "B", address = "https://b.com")

    @Test
    fun `the last deletion is at the end`() {
        assertEquals(listOf(Deletion(a), Deletion(b)), emptyList<Deletion>().withDeleted(a).withDeleted(b))
    }

    @Test
    fun `a bookmark deleted twice is undone once`() {
        assertEquals(listOf(Deletion(a)), emptyList<Deletion>().withDeleted(a).withDeleted(a))
    }

    @Test
    fun `saving a deleted address again is remembered`() {
        val deletions = listOf(Deletion(a), Deletion(b))

        assertEquals(listOf(Deletion(a, savedAgain = true), Deletion(b)), deletions.withSaved("HTTPS://A.com/"))
        assertEquals(deletions, deletions.withSaved("https://c.com"))
    }
}
