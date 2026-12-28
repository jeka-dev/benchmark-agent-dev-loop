package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `lists the newest first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `deletes a note, and still puts the next one first`() {
        insert("One", "Two")
        runBlocking { database.noteDao().delete(notes().first().id) }
        assertEquals(listOf("One"), texts())
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("One", "Two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Two", "One"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() {
        insert("One", "Two", "Three", "Four")
        setPinned("Three", true)
        setPinned("One", true) // the order of the pins does not matter
        assertEquals(listOf("Three", "One", "Four", "Two"), texts())
        insert("Five")
        assertEquals(listOf("Three", "One", "Five", "Four", "Two"), texts())
        setPinned("Three", false)
        assertEquals(listOf("One", "Five", "Four", "Three", "Two"), texts())
    }

    @Test
    fun `keeps the pins when it is closed and opened again`() {
        insert("One", "Two")
        setPinned("One", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("One" to true, "Two" to false), runBlocking { notes().map { it.text to it.pinned } })
    }

    @Test
    fun `keeps the notes of the version 1, without pins`() {
        createVersion1("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
        assertFalse(runBlocking { notes().any { it.pinned } })

        setPinned("One", true)
        insert("Four")
        assertEquals(listOf("One", "Four", "Three", "Two"), texts())
    }

    /** Creates the file as the version 1.0.0 of the application did: do not update it with the schema. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, 'd7c55ca0914d2aabc4067879f78bb329')")
            texts.forEach { db.execSQL("INSERT INTO note (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private suspend fun notes() = database.noteDao().pinnedThenNewestFirst().first()

    private fun texts() = runBlocking { notes().map { it.text } }
}
