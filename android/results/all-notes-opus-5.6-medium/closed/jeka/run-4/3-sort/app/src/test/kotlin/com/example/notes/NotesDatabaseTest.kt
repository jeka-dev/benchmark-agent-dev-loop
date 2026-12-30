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

/** The real Room database, in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `gives the newest first, also after a deletion`() {
        insert("one", "two", "three")
        assertEquals(listOf("three", "two", "one"), texts())

        runBlocking { database.noteDao().delete(notes().first()) }
        insert("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("one", "two")
        database.close()
        database = open()
        assertEquals(listOf("two", "one"), texts())
    }


    @Test
    fun `gives the pinned notes first, the newest first in each group`() {
        insert("one", "two", "three", "four")
        // The order in which they are pinned does not matter
        setPinned("three", true)
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), texts())

        insert("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())

        setPinned("three", false)
        assertEquals(listOf("one", "five", "four", "three", "two"), texts())
    }

    @Test
    fun `keeps the notes pinned when it is closed and opened again`() {
        insert("one", "two")
        setPinned("one", true)
        database.close()
        database = open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("one", "two")
        assertEquals(listOf(Note(2, "two", false), Note(1, "one", false)), notes())

        setPinned("one", true)
        insert("three")
        assertEquals(listOf("one", "three", "two"), texts())
    }

    /** Creates the file as version 1.0.0 of the application did. [database] opens it at its first use, after this. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES (42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun open() = NotesDatabase.open(context)

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun notes() = runBlocking { SortOrder.NEWEST.sort(database.noteDao().observeAll().first()) }

    private fun texts() = notes().map { it.text }
}
