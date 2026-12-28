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

/** The real Room database, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = open()

    private fun open() = NotesDatabase.open(context)

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    private suspend fun notes() = database.noteDao().observeNotes().first()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `keeps the notes, the newest first, once closed and opened again`() = runBlocking {
        listOf("one", "two", "three").forEach { database.noteDao().insert(Note(text = it)) }
        database.close()
        database = open()
        assertEquals(listOf("three", "two", "one"), notes().map { it.text })
    }

    @Test
    fun `deletes a note, and keeps the order of the next ones`() = runBlocking {
        listOf("one", "two").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().deleteById(notes().first().id)
        database.noteDao().insert(Note(text = "three"))
        assertEquals(listOf("three", "one"), notes().map { it.text })
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        insert("one", "two", "three", "four")
        setPinned("three", true)
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), notes().map { it.text })

        insert("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), notes().map { it.text })

        setPinned("three", false)
        assertEquals(listOf("one", "five", "four", "three", "two"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes pinned once closed and opened again`() = runBlocking {
        insert("one", "two")
        setPinned("one", true)
        database.close()
        database = open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of the version 1, not pinned`() = runBlocking {
        createVersion1("one", "two")
        assertEquals(
            listOf(Note(2, "two", pinned = false), Note(1, "one", pinned = false)),
            notes(),
        )

        setPinned("one", true)
        insert("three")
        assertEquals(listOf(1L, 3L, 2L), notes().map { it.id })
    }

    /** Creates the database as the version 1.0.0 of the application did, before Room opens it. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
