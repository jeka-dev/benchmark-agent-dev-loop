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

/** The real Room database, on a file, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty when created`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `returns the newest first, also after deleting the newest`() {
        insert("a", "b", "c")
        assertEquals(listOf("c", "b", "a"), texts())
        runBlocking { database.noteDao().deleteById(notes().first().id) }
        insert("d")
        assertEquals(listOf("d", "b", "a"), texts())
    }

    @Test
    fun `keeps the notes and the deletions when closed and opened again`() {
        insert("a", "b", "c")
        runBlocking { database.noteDao().deleteById(notes()[1].id) }
        database.close()
        database = open()
        assertEquals(listOf("c", "a"), texts())
    }

    @Test
    fun `returns the pinned first, also when closed and opened again`() {
        insert("a", "b", "c", "d")
        setPinned("a", true)
        setPinned("c", true)
        assertEquals(listOf("c", "a", "d", "b"), texts())
        database.close()
        database = open()
        assertEquals(listOf("c", "a", "d", "b"), texts())
        setPinned("c", false)
        assertEquals(listOf("a", "d", "c", "b"), texts())
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        database.close()
        createVersion1("a", "b")
        database = open()
        assertEquals(listOf(Note(2, "b"), Note(1, "a")), notes())
        insert("c")
        setPinned("a", true)
        assertEquals(listOf("a", "c", "b"), texts())
    }

    /** The database as the first version of the application created it. */
    private fun createVersion1(vararg texts: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("notes.db")
        context.openOrCreateDatabase("notes.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun notes() = runBlocking { SortOrder.NEWEST.sort(database.noteDao().observeAll().first()) }

    private fun texts() = notes().map { it.text }
}
