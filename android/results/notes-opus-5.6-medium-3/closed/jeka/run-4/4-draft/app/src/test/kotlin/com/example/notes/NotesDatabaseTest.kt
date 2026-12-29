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

/** The real Room database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `returns the newest first, also after a deletion`() {
        insert("one", "two")
        delete("two")
        insert("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("one", "two", "three")
        delete("two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `returns the pinned notes, then the others, the newest first in each group`() {
        insert("one", "two", "three", "four", "five")
        setPinned("four", true)
        setPinned("two", true)
        assertEquals(listOf("four", "two", "five", "three", "one"), texts())
        setPinned("four", false)
        assertEquals(listOf("two", "five", "four", "three", "one"), texts())
    }

    @Test
    fun `keeps the notes pinned when it is closed and opened again`() {
        insert("one", "two")
        setPinned("one", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("one", "two")
        assertEquals(listOf(Note(2, "two"), Note(1, "one")), notes())
        insert("three")
        setPinned("one", true)
        assertEquals(listOf("one", "three", "two"), texts())
    }

    /** The file as the version 1.0.0 of the application created it. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().deleteById(notes().single { it.text == text }.id)
    }

    private fun notes() = runBlocking { database.noteDao().observeAll().first() }

    private fun texts() = notes().map { it.text }
}
