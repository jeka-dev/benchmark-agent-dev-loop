package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotesTest {
    private val notes = listOf(Note(1, "Milk", true), Note(2, "apples"), Note(3, "Bread"))

    @Test
    fun blankIsIgnored() = assertNull(noteOf("  "))

    @Test
    fun textIsTrimmed() = assertEquals("Bread", noteOf(" Bread ")?.text)

    @Test
    fun newestFirst() = assertEquals(listOf(1L, 3L, 2L), ordered(notes, false).map { it.id })

    @Test
    fun alphabetical() = assertEquals(listOf(1L, 2L, 3L), ordered(notes, true).map { it.id })
}
