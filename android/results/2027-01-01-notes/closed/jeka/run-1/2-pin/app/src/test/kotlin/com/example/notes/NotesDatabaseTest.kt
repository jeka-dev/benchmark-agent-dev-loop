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

/** Room itself, with a real SQLite database in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    private suspend fun texts() = database.noteDao().pinnedThenNewestFirst().first().map { it.text }

    @After
    fun close() = database.close()

    @Test
    fun newestFirst() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun aNoteAddedAfterADeletionIsStillTheNewest() = runBlocking {
        val dao = database.noteDao()
        listOf("1", "2").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.pinnedThenNewestFirst().first().first().id)
        dao.insert(Note(text = "3"))
        assertEquals(listOf("3", "1"), texts())
    }

    @Test
    fun notesAreStillThereWhenTheDatabaseIsReopened() = runBlocking {
        database.noteDao().insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }

    @Test
    fun pinnedNotesComeFirstAndStayPinnedWhenTheDatabaseIsReopened() = runBlocking {
        listOf("1", "2", "3", "4").forEach { database.noteDao().insert(Note(text = it)) }
        setPinned("1", true)
        setPinned("3", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("3", "1", "4", "2"), texts())
        setPinned("3", false)
        assertEquals(listOf("1", "4", "3", "2"), texts())
    }

    @Test
    fun theNotesOfVersion1AreKeptAndCanBePinned() = runBlocking {
        createDatabaseOfVersion1("Buy milk", "Call Bob")
        assertEquals(
            listOf(Note(2, "Call Bob", pinned = false), Note(1, "Buy milk", pinned = false)),
            database.noteDao().pinnedThenNewestFirst().first(),
        )
        setPinned("Buy milk", true)
        database.noteDao().insert(Note(text = "New"))
        assertEquals(listOf("Buy milk", "New", "Call Bob"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) {
        val dao = database.noteDao()
        dao.setPinned(dao.pinnedThenNewestFirst().first().single { it.text == text }.id, pinned)
    }

    /** With the statements that Room ran in version 1.0.0 of the application. Don't change them. */
    private fun createDatabaseOfVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
