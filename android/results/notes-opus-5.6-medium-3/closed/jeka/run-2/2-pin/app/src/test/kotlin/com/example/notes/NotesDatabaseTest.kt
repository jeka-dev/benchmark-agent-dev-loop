package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The storage, with the real Room database in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = database.noteDao().observeAll().first()

    private suspend fun insert(text: String) = database.noteDao().insert(Note(text = text))

    @Test
    fun `gives the newest first, also after the newest has been deleted`() = runBlocking {
        insert("one")
        insert("two")
        insert("three")
        database.noteDao().delete(notes().first())
        insert("four")
        assertEquals(listOf("four", "two", "one"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        insert("one")
        insert("two")
        database.close()
        database = open()
        assertEquals(listOf("two", "one"), notes().map { it.text })
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    @Test
    fun `gives the pinned notes first, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { insert(it) }
        setPinned("three", true)
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), notes().map { it.text })
        insert("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), notes().map { it.text })
        setPinned("one", false)
        assertEquals(listOf("three", "five", "four", "two", "one"), notes().map { it.text })
    }

    @Test
    fun `keeps a note pinned when closed and opened again`() = runBlocking {
        insert("one")
        insert("two")
        setPinned("one", true)
        database.close()
        database = open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        createVersion1("one", "two")
        assertEquals(listOf(Note(2, "two"), Note(1, "one")), notes())
        assertFalse(notes().any { it.pinned })

        setPinned("one", true)
        insert("three")
        assertEquals(listOf("one", "three", "two"), notes().map { it.text })
        assertTrue(notes().first().pinned)
    }

    /** The file as the version 1 of the application created it. The database opens it at its first use. */
    private fun createVersion1(vararg texts: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.openOrCreateDatabase("notes.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
