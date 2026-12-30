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

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = SortOrder.NEWEST.sort(database.noteDao().observeAll().first())

    private suspend fun add(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first, also after deleting the newest`() = runBlocking {
        add("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), notes().map { it.text })
        database.noteDao().deleteById(notes().first().id)
        add("Four")
        assertEquals(listOf("Four", "Two", "One"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        add("One", "Two")
        database.close()
        database = open()
        assertEquals(listOf("Two", "One"), notes().map { it.text })
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        add("One", "Two", "Three", "Four")
        // Pinned in this order: only the age of the notes counts, not when they were pinned.
        setPinned("Three", true)
        setPinned("One", true)
        assertEquals(listOf("Three", "One", "Four", "Two"), notes().map { it.text })
        add("Five")
        assertEquals(listOf("Three", "One", "Five", "Four", "Two"), notes().map { it.text })
        setPinned("Three", false)
        assertEquals(listOf("One", "Five", "Four", "Three", "Two"), notes().map { it.text })
    }

    @Test
    fun `keeps the pins when closed and opened again`() = runBlocking {
        add("One", "Two")
        setPinned("One", true)
        database.close()
        database = open()
        assertEquals(listOf("One" to true, "Two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            // The schema that Room created in version 1.
            it.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            it.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            it.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            it.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Old'), (7, 'Recent')")
            it.version = 1
        }

        assertEquals(listOf(Note(7, "Recent", false), Note(3, "Old", false)), notes())

        setPinned("Old", true)
        add("New")
        assertEquals(listOf("Old", "New", "Recent"), notes().map { it.text })
    }
}
