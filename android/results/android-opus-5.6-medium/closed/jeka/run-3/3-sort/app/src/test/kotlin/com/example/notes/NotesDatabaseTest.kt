package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun isEmptyAtFirst() = assertEquals(emptyList<String>(), texts())

    @Test
    fun listsTheNewestFirst() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun aNoteAddedAfterDeletingTheNewestIsStillFirst() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun keepsTheNotesWhenReopened() {
        insert("One", "Two", "Three")
        delete("Two")

        database.close()
        database = open()

        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun listsThePinnedNotesFirstTheNewestFirstInEachGroup() {
        insert("One", "Two", "Three", "Four")
        setPinned("Three", true)
        setPinned("One", true)
        assertEquals(listOf("Three", "One", "Four", "Two"), texts())

        insert("Five")
        assertEquals(listOf("Three", "One", "Five", "Four", "Two"), texts())

        setPinned("Three", false)
        assertEquals(listOf("One", "Five", "Four", "Three", "Two"), texts())
    }

    @Test
    fun keepsTheNotesPinnedWhenReopened() {
        insert("One", "Two")
        setPinned("One", true)

        database.close()
        database = open()

        assertEquals(listOf("One" to true, "Two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun keepsTheNotesOfVersion1() {
        createVersion1Database("One", "Two", "Deleted")

        assertEquals(listOf(Note(2, "Two"), Note(1, "One")), notes())

        setPinned("One", true)
        insert("Three")
        assertEquals(listOf(Note(1, "One", pinned = true), Note(4, "Three"), Note(2, "Two")), notes())
    }

    /** Creates the file as version 1 of the application did: this SQL is the one Room generated for it. */
    private fun createVersion1Database(vararg texts: String) {
        val file = ApplicationProvider.getApplicationContext<Context>().getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.execSQL("DELETE FROM notes WHERE text = 'Deleted'")
            db.version = 1
        }
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private fun notes(): List<Note> = runBlocking { database.noteDao().observePinnedThenNewestFirst().first() }

    private fun texts() = notes().map { it.text }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().deleteById(notes().single { it.text == text }.id)
    }
}
