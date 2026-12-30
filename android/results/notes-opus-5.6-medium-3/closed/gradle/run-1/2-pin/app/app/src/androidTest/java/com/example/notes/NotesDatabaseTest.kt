package com.example.notes

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real Room database. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: NotesDatabase

    @Before
    fun setUp() {
        context.deleteDatabase("test.db")
        database = open()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("test.db")
    }

    @Test
    fun theDatabaseIsEmptyAtFirst() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun theNotesAreStillThereWhenTheDatabaseIsOpenedAgain() = runTest {
        database.noteDao().insert(Note(text = "one"))
        database.noteDao().insert(Note(text = "two"))

        database.close()
        database = open()

        assertEquals(listOf("one", "two"), texts().sorted())
    }

    @Test
    fun theIdOfADeletedNoteIsNotUsedAgain() = runTest {
        val dao = database.noteDao()
        dao.insert(Note(text = "one"))
        val deleted = dao.observeAll().first().single()

        dao.delete(deleted.id)
        dao.insert(Note(text = "two"))

        assertTrue(dao.observeAll().first().single().id > deleted.id)
    }

    @Test
    fun aNoteIsStillPinnedWhenTheDatabaseIsOpenedAgain() = runTest {
        database.noteDao().insert(Note(text = "one"))
        database.noteDao().insert(Note(text = "two"))
        val one = database.noteDao().observeAll().first().single { it.text == "one" }
        database.noteDao().setPinned(one.id, true)

        database.close()
        database = open()

        val pinned = database.noteDao().observeAll().first().filter { it.pinned }
        assertEquals(listOf("one"), pinned.map { it.text })
    }

    /** The statements are those of schemas/.../1.json. */
    @Test
    fun theNotesOfVersion1AreKeptAndNotPinned() = runTest {
        database.close()
        context.deleteDatabase("test.db")
        context.openOrCreateDatabase("test.db", Context.MODE_PRIVATE, null).use {
            it.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            it.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            it.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            it.execSQL("INSERT INTO notes (id, text) VALUES (3, 'one'), (7, 'two')")
            it.version = 1
        }

        database = open()

        assertEquals(
            listOf(Note(3, "one", pinned = false), Note(7, "two", pinned = false)),
            database.noteDao().observeAll().first().sortedBy { it.id },
        )
    }

    private fun open() = NotesDatabase.open(context, "test.db")

    private suspend fun texts() = database.noteDao().observeAll().first().map { it.text }
}
