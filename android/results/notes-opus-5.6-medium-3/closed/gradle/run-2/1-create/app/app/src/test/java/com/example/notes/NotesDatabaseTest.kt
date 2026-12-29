package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first, also after the newest was deleted`() = runTest {
        for (text in listOf("b", "c", "a")) insert(text)
        assertEquals(listOf("a", "c", "b"), texts())

        database.noteDao().delete(notes().first().id)
        insert("d")
        assertEquals(listOf("d", "c", "b"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() = runTest {
        for (text in listOf("first", "deleted", "last")) insert(text)
        database.noteDao().delete(notes().single { it.text == "deleted" }.id)

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("last", "first"), texts())
    }

    private suspend fun insert(text: String) = database.noteDao().insert(Note(text = text))

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun texts() = notes().map { it.text }
}
