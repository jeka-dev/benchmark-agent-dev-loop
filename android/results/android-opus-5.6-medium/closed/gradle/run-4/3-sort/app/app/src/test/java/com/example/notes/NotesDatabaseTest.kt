package com.example.notes

import android.database.sqlite.SQLiteDatabase
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SortOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(RuntimeEnvironment.getApplication())

    private suspend fun notes() = SortOrder.NEWEST.sort(database.noteDao().observeAll().first())

    private suspend fun add(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        add("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun `a note added after deleting the newest is still the newest`() = runBlocking {
        add("1", "2")
        database.noteDao().delete(notes().first().id)
        add("3")
        assertEquals(listOf("3", "1"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        add("kept", "deleted", "also kept")
        database.noteDao().delete(notes()[1].id)
        val before = notes()

        database.close()
        database = open()

        assertEquals(listOf("also kept", "kept"), before.map { it.text })
        assertEquals(before, notes())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        add("1", "2", "3", "4", "5")
        setPinned("4", true)
        setPinned("2", true) // the order of pinning does not matter
        assertEquals(listOf("4", "2", "5", "3", "1"), notes().map { it.text })

        add("6")
        assertEquals(listOf("4", "2", "6", "5", "3", "1"), notes().map { it.text })

        setPinned("4", false)
        assertEquals(listOf("2", "6", "5", "4", "3", "1"), notes().map { it.text })
    }

    @Test
    fun `a note stays pinned when closed and opened again`() = runBlocking {
        add("pinned", "other")
        setPinned("pinned", true)

        database.close()
        database = open()

        assertEquals(listOf("pinned" to true, "other" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1 of the database, not pinned`() = runBlocking {
        // The database is opened lazily, so nothing has created the file yet.
        val file = RuntimeEnvironment.getApplication().getDatabasePath("notes.db")
        assertFalse(file.exists())
        file.parentFile!!.mkdirs()
        // The schema is the one of schemas/com.example.notes.data.NotesDatabase/1.json.
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL(
                "CREATE TABLE `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            old.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Buy milk'), (7, 'Call Bob')")
            old.version = 1
        }

        assertEquals(listOf(Note(7, "Call Bob"), Note(3, "Buy milk")), notes())

        setPinned("Buy milk", true)
        add("New")
        assertEquals(listOf("Buy milk", "New", "Call Bob"), notes().map { it.text })
    }
}
