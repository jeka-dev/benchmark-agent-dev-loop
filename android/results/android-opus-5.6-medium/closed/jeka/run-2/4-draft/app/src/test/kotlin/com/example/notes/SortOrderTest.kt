package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SortOrderTest {

    private fun sortAToZ(vararg texts: String) =
        SortOrder.A_Z.sort(texts.mapIndexed { index, text -> Note(text, id = index + 1L) })

    @Test
    fun ignoresCase() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            sortAToZ("Date", "cherry", "Banana", "apple").map { it.text },
        )
    }

    @Test
    fun putsAccentedLettersNextToTheirBaseLetter() {
        assertEquals(listOf("eclair", "Élan", "zoo"), sortAToZ("zoo", "Élan", "eclair").map { it.text })
    }

    @Test
    fun listsTheNewestFirstAmongTheSameTexts() {
        assertEquals(listOf(3L, 2L, 1L), sortAToZ("Milk", "milk", "MILK").map { it.id })
    }
}
