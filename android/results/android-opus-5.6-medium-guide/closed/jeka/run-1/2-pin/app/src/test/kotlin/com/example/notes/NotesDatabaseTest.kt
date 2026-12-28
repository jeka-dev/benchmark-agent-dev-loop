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

@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private fun texts() = runBlocking { database.noteDao().pinnedThenNewestFirst().first().map(Note::text) }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        val dao = database.noteDao()
        dao.setPinned(dao.pinnedThenNewestFirst().first().single { it.text == text }.id, pinned)
    }

    @Test
    fun isEmptyAtFirst() = assertEquals(emptyList<String>(), texts())

    @Test
    fun listsNewestFirst() {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun deletesOnlyTheGivenNote() {
        insert("a", "b", "c")
        runBlocking {
            val dao = database.noteDao()
            dao.delete(dao.pinnedThenNewestFirst().first().single { it.text == "b" }.id)
        }
        assertEquals(listOf("c", "a"), texts())
    }

    @Test
    fun keepsNotesWhenReopened() {
        insert("a", "b")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("b", "a"), texts())
    }

    @Test
    fun listsPinnedNotesFirstThenNewestFirstInEachGroup() {
        insert("a", "b", "c", "d", "e")
        // The order of pinning does not matter
        setPinned("d", true)
        setPinned("b", true)
        assertEquals(listOf("d", "b", "e", "c", "a"), texts())

        insert("f")
        assertEquals(listOf("d", "b", "f", "e", "c", "a"), texts())

        setPinned("d", false)
        assertEquals(listOf("b", "f", "e", "d", "c", "a"), texts())
    }

    @Test
    fun keepsPinsWhenReopened() {
        insert("a", "b")
        setPinned("a", true)
        database.close()
        database = NotesDatabase.open(context)
        val notes = runBlocking { database.noteDao().pinnedThenNewestFirst().first() }
        assertEquals(listOf("a" to true, "b" to false), notes.map { it.text to it.pinned })
    }

    /** The schema below is the one of the version 1 of the application, already on phones: do not change it. */
    @Test
    fun keepsNotesOfVersion1() {
        database.close()
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            v1.execSQL("INSERT INTO notes (text) VALUES ('a'), ('b')")
            v1.version = 1
        }

        database = NotesDatabase.open(context)
        val notes = runBlocking { database.noteDao().pinnedThenNewestFirst().first() }
        assertEquals(listOf(Note(2, "b", false), Note(1, "a", false)), notes)

        setPinned("a", true)
        insert("c")
        assertEquals(listOf("a", "c", "b"), texts())
    }
}
