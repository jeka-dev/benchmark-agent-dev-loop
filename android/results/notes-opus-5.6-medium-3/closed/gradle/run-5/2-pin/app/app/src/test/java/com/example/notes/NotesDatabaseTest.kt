package com.example.notes

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the real Room database, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesDatabaseTest {
    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private suspend fun notes() = database.noteDao().observePinnedThenNewestFirst().first()

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @After
    fun tearDown() = database.close()

    @Test
    fun startsEmpty() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun listsTheNewestFirst() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun aNoteAddedAfterADeletionIsStillTheNewest() = runBlocking {
        insert("one", "two")
        val deleted = notes().first()
        database.noteDao().delete(deleted.id)
        insert("three")
        assertEquals(listOf("three", "one"), notes().map { it.text })
        assertTrue(notes().first().id > deleted.id)
    }

    @Test
    fun notesAndDeletionsSurviveReopening() = runBlocking {
        insert("one", "two", "three")
        database.noteDao().delete(notes()[1].id)
        database.close()
        database = open()
        assertEquals(listOf("three", "one"), notes().map { it.text })
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().first { it.text == text }.id, pinned)

    @Test
    fun listsThePinnedNotesFirstThenTheNewestFirstInEachGroup() = runBlocking {
        insert("1", "2", "3", "4", "5")
        // The order in which notes are pinned does not matter.
        setPinned("4", true)
        setPinned("2", true)
        assertEquals(listOf("4", "2", "5", "3", "1"), notes().map { it.text })

        insert("6")
        assertEquals(listOf("4", "2", "6", "5", "3", "1"), notes().map { it.text })

        setPinned("4", false)
        assertEquals(listOf("2", "6", "5", "4", "3", "1"), notes().map { it.text })
    }

    @Test
    fun pinsSurviveReopening() = runBlocking {
        insert("one", "two", "three")
        setPinned("one", true)
        setPinned("two", true)
        setPinned("two", false)
        database.close()
        database = open()
        assertEquals(listOf("one" to true, "three" to false, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun theNotesOfVersion1AreKeptByTheUpgrade() = runBlocking {
        database.close()
        createVersion1Database("one", "two")
        database = open()

        assertEquals(listOf(Note(2, "two"), Note(1, "one")), notes())

        insert("three")
        setPinned("one", true)
        assertEquals(listOf("one", "three", "two"), notes().map { it.text })
    }

    /** Creates the file as version 1 of the application did: see schemas/…/1.json. */
    private fun createVersion1Database(vararg texts: String) {
        val file = ApplicationProvider.getApplicationContext<Application>().getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
