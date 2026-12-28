package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {

    private var database = open()
    private val dao get() = database.noteDao()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `lists the newest note first`() {
        insert("one", "two", "three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note`() {
        insert("same", "other", "same")
        runBlocking { dao.delete(dao.pinnedThenNewestFirst().first().first()) }
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `keeps the notes and their order when it is closed and opened again`() {
        insert("one", "two")
        database.close()
        database = open()
        insert("three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() {
        insert("one", "two", "three", "four")
        setPinned("one", true)
        setPinned("three", true)
        assertEquals(listOf("three", "one", "four", "two"), texts())

        setPinned("three", false)
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    @Test
    fun `keeps a note pinned when it is closed and opened again`() {
        insert("one", "two")
        setPinned("one", true)
        database.close()
        database = open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("one", "two")
        assertEquals(listOf("two" to false, "one" to false), notes().map { it.text to it.pinned })

        insert("three")
        setPinned("one", true)
        assertEquals(listOf("one", "three", "two"), texts())
    }

    /** Writes the file as the version 1 of the application did, with the SQL which Room generated for it. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun open() = NotesDatabase.open(context)

    private fun insert(vararg texts: String) = runBlocking { texts.forEach { dao.insert(Note(text = it)) } }

    private fun setPinned(text: String, pinned: Boolean) =
        runBlocking { dao.setPinned(notes().single { it.text == text }.id, pinned) }

    private fun notes() = runBlocking { dao.pinnedThenNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}
