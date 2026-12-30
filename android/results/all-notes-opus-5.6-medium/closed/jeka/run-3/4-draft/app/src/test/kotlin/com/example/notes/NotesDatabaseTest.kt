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

/** The storage, with the real Room database, in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `gives the newest first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `gives the newest first after the deletion of the newest`() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `keeps the notes and the deletions when closed and opened again`() {
        insert("One", "Two", "Three")
        delete("Two")
        database.close()
        database = open()
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `gives the pinned notes first, the newest first in each group`() {
        insert("One", "Two", "Three", "Four")
        setPinned("Three", true)
        setPinned("One", true) // The order is the one of creation, not of pinning
        assertEquals(listOf("Three", "One", "Four", "Two"), texts())
        insert("Five")
        assertEquals(listOf("Three", "One", "Five", "Four", "Two"), texts())
        setPinned("Three", false)
        assertEquals(listOf("One", "Five", "Four", "Three", "Two"), texts())
    }

    @Test
    fun `keeps the notes pinned when closed and opened again`() {
        insert("One", "Two")
        setPinned("One", true)
        database.close()
        database = open()
        assertEquals(listOf("One" to true, "Two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("One", "Two")
        assertEquals(listOf("Two" to false, "One" to false), notes().map { it.text to it.pinned })
        setPinned("One", true)
        insert("Three")
        assertEquals(listOf("One", "Three", "Two"), texts())
    }

    /** Creates the file as version 1 of the application did. The database is opened on first use, after that. */
    private fun createVersion1(vararg texts: String) {
        val file = ApplicationProvider.getApplicationContext<Context>().getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private fun notes() = runBlocking { database.noteDao().observeAll().first().sortedBy(SortOrder.NEWEST) }

    private fun texts() = notes().map { it.text }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().delete(notes().single { it.text == text }.id)
    }
}
