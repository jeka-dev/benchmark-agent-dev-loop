package com.example.notes

import android.app.Application
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesDatabaseTest {

    @Test
    fun `the notes are still there when the database is opened again`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()

        val before = NotesDatabase.open(context)
        before.noteDao().insert(Note(text = "one"))
        before.noteDao().insert(Note(text = "two"))
        before.close()

        val after = NotesDatabase.open(context)
        val notes = after.noteDao().observeNewestFirst().first()
        after.close()

        assertEquals(listOf("two", "one"), notes.map { it.text })
    }
}
