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

    @Test
    fun `lists the newest first`() = runBlocking {
        insert("First", "Second", "Third")
        assertEquals(listOf("Third", "Second", "First"), texts())
    }

    @Test
    fun `a note added after a deletion is still the newest`() = runBlocking {
        insert("First", "Second")
        database.noteDao().delete(notes().first().id)
        insert("Third")
        assertEquals(listOf("Third", "First"), texts())
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
        insert("Kept", "Deleted")
        database.noteDao().delete(notes().first().id)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Kept"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        insert("1", "2", "3", "4", "5")
        setPinned("4", true)
        setPinned("2", true)
        assertEquals(listOf("4", "2", "5", "3", "1"), texts())
        insert("6")
        assertEquals(listOf("4", "2", "6", "5", "3", "1"), texts())
        setPinned("4", false)
        assertEquals(listOf("2", "6", "5", "4", "3", "1"), texts())
    }

    @Test
    fun `keeps the notes pinned when closed and opened again`() = runBlocking {
        insert("Pinned", "Other")
        setPinned("Pinned", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Pinned" to true, "Other" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        createVersion1("First", "Second")
        assertEquals(listOf(Note(2, "Second", false), Note(1, "First", false)), notes())
        setPinned("First", true)
        insert("Third")
        assertEquals(listOf(Note(1, "First", true), Note(3, "Third"), Note(2, "Second")), notes())
    }

    /** The database file as version 1 of the application created it. Room opens it on first use only. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        check(!file.exists())
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    private suspend fun insert(vararg texts: String) = texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun notes() = database.noteDao().observeAll().first().sortedBy(SortOrder.NEWEST)

    private suspend fun texts() = notes().map { it.text }
}
