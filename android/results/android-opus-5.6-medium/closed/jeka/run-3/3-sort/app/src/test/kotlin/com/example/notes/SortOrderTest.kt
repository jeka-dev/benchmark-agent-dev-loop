package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SortOrderTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun tearDown() = Locale.setDefault(defaultLocale)

    @Test
    fun alphabeticalIgnoresCase() =
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), alphabetical("Date", "cherry", "Banana", "apple"))

    @Test
    fun alphabeticalPutsAccentedLettersNextToTheirBaseLetter() =
        assertEquals(listOf("Eat", "Éclair", "Egg", "Zoo"), alphabetical("Zoo", "Éclair", "Egg", "Eat"))

    @Test
    fun alphabeticalKeepsTheNewestFirstWhenOnlyTheCaseDiffers() {
        assertEquals(listOf("same", "SAME", "Same"), alphabetical("same", "SAME", "Same"))
    }

    /** Sorts notes given the newest first. */
    private fun alphabetical(vararg texts: String): List<String> {
        val notes = texts.mapIndexed { i, text -> Note(id = (texts.size - i).toLong(), text = text) }
        return SortOrder.ALPHABETICAL.sort(notes).map { it.text }
    }
}
