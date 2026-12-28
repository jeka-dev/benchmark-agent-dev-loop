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

/** The real Room database, on the JVM through Robolectric. */
@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists newest first and deletes by id`() = runBlocking {
        listOf("one", "two", "three").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("three", "two", "one"), texts())

        dao.deleteById(dao.observePinnedThenNewest().first()[1].id)
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `notes are still there after closing and reopening`() = runBlocking {
        dao.insert(Note(text = "Buy milk"))
        database.close()

        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }

    @Test
    fun `lists pinned notes first, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { dao.insert(Note(text = it)) }
        val ids = dao.observePinnedThenNewest().first().associate { it.text to it.id }

        dao.setPinned(ids.getValue("three"), true)
        dao.setPinned(ids.getValue("one"), true)
        assertEquals(listOf("three", "one", "four", "two"), texts())

        dao.setPinned(ids.getValue("three"), false)
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    @Test
    fun `a note stays pinned after closing and reopening`() = runBlocking {
        dao.insert(Note(text = "one"))
        dao.insert(Note(text = "two"))
        dao.setPinned(dao.observePinnedThenNewest().first().last().id, true)
        database.close()

        database = NotesDatabase.open(context)
        assertEquals(
            listOf("one" to true, "two" to false),
            dao.observePinnedThenNewest().first().map { it.text to it.pinned },
        )
    }

    @Test
    fun `notes of version 1 are kept, unpinned, and can be pinned`() = runBlocking {
        // The table exactly as Room created it in version 1 (see schemas/.../1.json).
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            old.execSQL("INSERT INTO notes (text) VALUES ('Buy milk'), ('Call Bob')")
            old.version = 1
        }

        val migrated = dao.observePinnedThenNewest().first()
        assertEquals(listOf(Note(2, "Call Bob"), Note(1, "Buy milk")), migrated)

        dao.setPinned(1, true)
        dao.insert(Note(text = "new"))
        assertEquals(listOf("Buy milk", "new", "Call Bob"), texts())
    }

    private suspend fun texts() = dao.observePinnedThenNewest().first().map { it.text }
}
