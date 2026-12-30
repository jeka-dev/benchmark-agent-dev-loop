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

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = database.noteDao().observeAll().first()

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun `deletes a note`() = runBlocking {
        listOf("one", "two").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().delete(notes().first { it.text == "one" }.id)
        assertEquals(listOf("two"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        database.noteDao().insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), notes().map { it.text })
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().first { it.text == text }.id, pinned)

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        listOf("a", "b", "c", "d").forEach { database.noteDao().insert(Note(text = it)) }
        // The order in which they are pinned does not matter
        setPinned("c", true)
        setPinned("a", true)
        assertEquals(listOf("c", "a", "d", "b"), notes().map { it.text })

        setPinned("c", false)
        assertEquals(listOf("a", "d", "c", "b"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes pinned when closed and opened again`() = runBlocking {
        listOf("a", "b").forEach { database.noteDao().insert(Note(text = it)) }
        setPinned("a", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("a" to true, "b" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of the version 1, not pinned`() = runBlocking {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        // The schema of the version 1, as it is on the phones: do not change it
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL)")
            it.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Buy milk'), (7, 'Call Bob')")
            it.version = 1
        }
        assertEquals(listOf(Note(7, "Call Bob"), Note(3, "Buy milk")), notes())

        setPinned("Buy milk", true)
        database.noteDao().insert(Note(text = "New"))
        assertEquals(listOf("Buy milk", "New", "Call Bob"), notes().map { it.text })
    }
}
