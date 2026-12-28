package com.example.notes

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SortOrderTest {

    @Test
    fun `the orders alternate`() {
        assertEquals(SortOrder.ALPHABETICAL, SortOrder.NEWEST.next())
        assertEquals(SortOrder.NEWEST, SortOrder.ALPHABETICAL.next())
    }

    @Test
    fun `A-Z ignores the case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            alphabetical("cherry", "Banana", "Date", "apple"),
        )
    }

    @Test
    fun `A-Z puts accented letters next to the plain ones`() {
        assertEquals(listOf("eclair", "Élan", "fig"), alphabetical("fig", "Élan", "eclair"))
    }

    @Test
    fun `A-Z keeps the newest first among the same texts`() {
        val notes = listOf(Note(3, "milk"), Note(2, "Milk"), Note(1, "milk"))
        assertEquals(notes, SortOrder.ALPHABETICAL.sort(notes))
    }

    @Test
    fun `the pinned notes come first, in the chosen order`() {
        val a = Note(1, "a")
        val b = Note(2, "B", pinned = true)
        val c = Note(3, "c")
        val d = Note(4, "d", pinned = true)
        val newestFirst = listOf(d, c, b, a)
        assertEquals(listOf(d, b, c, a), SortOrder.NEWEST.sort(newestFirst))
        assertEquals(listOf(b, d, a, c), SortOrder.ALPHABETICAL.sort(newestFirst))
    }

    private fun alphabetical(vararg texts: String): List<String> =
        SortOrder.ALPHABETICAL.sort(texts.map { Note(text = it) }).map { it.text }
}
