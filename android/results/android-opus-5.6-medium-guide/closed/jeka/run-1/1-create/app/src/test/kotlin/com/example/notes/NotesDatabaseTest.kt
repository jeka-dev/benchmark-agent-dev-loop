package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private fun texts() = runBlocking { database.noteDao().newestFirst().first().map(Note::text) }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    @Test
    fun isEmptyAtFirst() = assertEquals(emptyList<String>(), texts())

    @Test
    fun listsNewestFirst() {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun deletesOnlyTheGivenNote() {
        insert("a", "b", "c")
        runBlocking {
            val dao = database.noteDao()
            dao.delete(dao.newestFirst().first().single { it.text == "b" }.id)
        }
        assertEquals(listOf("c", "a"), texts())
    }

    @Test
    fun keepsNotesWhenReopened() {
        insert("a", "b")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("b", "a"), texts())
    }
}
