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

/** The real Room database, in a file, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `gives the newest note first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `a note added after a deletion is still the first`() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `keeps the notes and the deletions when it is opened again`() {
        insert("One", "Two", "Three")
        delete("Two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `gives the pinned notes, then the others, the newest first in each group`() {
        insert("One", "Two", "Three", "Four", "Five")
        // The order in which they are pinned does not matter
        setPinned("Four", true)
        setPinned("Two", true)
        assertEquals(listOf("Four", "Two", "Five", "Three", "One"), texts())

        setPinned("Four", false)
        assertEquals(listOf("Two", "Five", "Four", "Three", "One"), texts())
    }

    @Test
    fun `keeps the pinned notes when it is opened again`() {
        insert("One", "Two", "Three")
        setPinned("One", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("One", "Three", "Two"), texts())
        assertEquals(listOf(true, false, false), notes().map { it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            v1.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Old'), (7, 'Recent')")
            v1.version = 1
        }
        assertEquals(listOf(Note(7, "Recent"), Note(3, "Old")), notes())

        insert("New")
        setPinned("Old", true)
        assertEquals(listOf("Old", "New", "Recent"), texts())
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().delete(notes().single { it.text == text }.id)
    }

    private fun notes() = runBlocking { database.noteDao().pinnedThenNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}
