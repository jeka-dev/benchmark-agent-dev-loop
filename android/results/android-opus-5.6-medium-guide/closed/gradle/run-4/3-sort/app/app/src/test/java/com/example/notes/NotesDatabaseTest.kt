package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import com.example.notes.data.NotesRepository
import com.example.notes.data.SortOrder
import com.example.notes.data.sortedInOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, on the JVM thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val repository get() = NotesRepository(database.noteDao())

    @After
    fun close() = database.close()

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun notes() = repository.notes.first().sortedInOrder(SortOrder.NEWEST)

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `a new database is empty`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `notes are listed newest first`() = runTest {
        listOf("b", "c", "a").forEach { repository.add(it) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `notes and deletions survive reopening the database`() = runTest {
        listOf("One", "Two", "Three").forEach { repository.add(it) }
        repository.delete(notes().single { it.text == "Two" })
        reopen()
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `a note added after deleting the newest and reopening is still first`() = runTest {
        repository.add("Old")
        repository.add("Deleted")
        repository.delete(notes().first())
        reopen()
        repository.add("New")
        assertEquals(listOf("New", "Old"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(notes().single { it.text == text }, pinned)

    @Test
    fun `pinned notes come first, the newest first in each group`() = runTest {
        listOf("1", "2", "3", "4", "5").forEach { repository.add(it) }
        // Pinned in the reverse order: the age of the note counts, not that of the pin.
        setPinned("4", true)
        setPinned("2", true)
        assertEquals(listOf("4", "2", "5", "3", "1"), texts())
        repository.add("6")
        assertEquals(listOf("4", "2", "6", "5", "3", "1"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() = runTest {
        listOf("1", "2", "3").forEach { repository.add(it) }
        setPinned("2", true)
        setPinned("2", false)
        assertEquals(listOf("3", "2", "1"), texts())
    }

    @Test
    fun `pins survive reopening the database`() = runTest {
        listOf("1", "2", "3").forEach { repository.add(it) }
        setPinned("1", true)
        setPinned("2", true)
        setPinned("2", false)
        reopen()
        assertEquals(
            listOf("1" to true, "3" to false, "2" to false),
            notes().map { it.text to it.pinned },
        )
    }

    @Test
    fun `notes stored by version 1 are kept, unpinned, and can be pinned`() = runTest {
        // The tables as created by version 1: see schemas/…/1.json.
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL(
                "CREATE TABLE `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            v1.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Old'), (7, 'Newer')")
            v1.version = 1
        }

        assertEquals(listOf(Note(7, "Newer"), Note(3, "Old")), notes())
        setPinned("Old", true)
        repository.add("New")
        assertEquals(listOf("Old", "New", "Newer"), texts())
    }
}
