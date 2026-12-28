package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real Room database, on a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun close() = database.close()

    private suspend fun notes() = database.noteDao().observeAll().first()
    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `the notes are listed newest first`() = runBlocking {
        for (text in listOf("b", "c", "a")) database.noteDao().insert(Note(text = text))
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `a note is deleted by its id`() = runBlocking {
        for (text in listOf("one", "two", "three")) database.noteDao().insert(Note(text = text))
        database.noteDao().delete(notes().single { it.text == "two" }.id)
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `the notes are kept when the database is closed and opened again`() = runBlocking {
        for (text in listOf("one", "two")) database.noteDao().insert(Note(text = text))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    @Test
    fun `the pinned notes come first, the newest first in each group`() = runBlocking {
        for (text in listOf("1", "2", "3", "4", "5")) database.noteDao().insert(Note(text = text))
        // The order in which they are pinned does not matter.
        setPinned("4", true)
        setPinned("2", true)
        assertEquals(listOf("4", "2", "5", "3", "1"), texts())
        setPinned("4", false)
        assertEquals(listOf("2", "5", "4", "3", "1"), texts())
    }

    @Test
    fun `a note stays pinned when the database is closed and opened again`() = runBlocking {
        for (text in listOf("one", "two")) database.noteDao().insert(Note(text = text))
        setPinned("one", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `the notes of version 1 are kept, not pinned`() = runBlocking {
        createVersion1("one", "two")
        assertEquals(
            listOf(Note(2, "two", pinned = false), Note(1, "one", pinned = false)),
            notes(),
        )
        // The database works as usual afterwards.
        database.noteDao().insert(Note(text = "three"))
        setPinned("one", true)
        assertEquals(listOf("one", "three", "two"), texts())
    }

    /** Creates the file as version 1 of the application did: see schemas/.../1.json. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES (42, '676de143168f787ba883a93e2777812b')")
            for (text in texts) db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(text))
            db.version = 1
        }
    }
}
