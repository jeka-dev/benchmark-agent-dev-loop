package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    @Test
    fun `it is empty at first`() = runBlocking {
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun `the notes are still there, in order, after reopening the database`() = runBlocking {
        for (text in listOf("one", "two", "three")) dao.insert(Note(text = text))
        reopen()
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `a deleted note does not come back`() = runBlocking {
        for (text in listOf("same", "other", "same")) dao.insert(Note(text = text))
        dao.delete(dao.observeAll().first().first().id)
        reopen()
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `a note added after deleting the newest one is first`() = runBlocking {
        for (text in listOf("one", "two")) dao.insert(Note(text = text))
        val deleted = dao.observeAll().first().first()
        dao.delete(deleted.id)
        dao.insert(Note(text = "three"))
        val notes = dao.observeAll().first()
        assertEquals(listOf("three", "one"), notes.map { it.text })
        assertTrue(notes.first().id > deleted.id)
    }

    @Test
    fun `the pinned notes are first, the newest first in each group, after reopening too`() = runBlocking {
        for (text in listOf("one", "two", "three", "four")) dao.insert(Note(text = text))
        val ids = dao.observeAll().first().associate { it.text to it.id }
        // The order of pinning does not matter.
        dao.setPinned(ids.getValue("three"), true)
        dao.setPinned(ids.getValue("one"), true)
        assertEquals(listOf("three", "one", "four", "two"), texts())

        reopen()
        assertEquals(listOf("three", "one", "four", "two"), texts())
        assertEquals(listOf(true, true, false, false), dao.observeAll().first().map { it.pinned })

        dao.setPinned(ids.getValue("three"), false)
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    @Test
    fun `the notes of version 1 are kept, not pinned`() = runBlocking {
        createVersion1("one", "two", "three")

        val notes = dao.observeAll().first()
        assertEquals(
            listOf(Note(3, "three"), Note(2, "two"), Note(1, "one")),
            notes,
        )

        dao.setPinned(1, true)
        dao.insert(Note(text = "four"))
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    /** Creates the database file as the version 1 did, from its exported schema. */
    private fun createVersion1(vararg texts: String) {
        val schema = JSONObject(File("schemas/com.example.notes.NotesDatabase/1.json").readText())
            .getJSONObject("database")
        val table = schema.getJSONArray("entities").getJSONObject(0)
        val setup = schema.getJSONArray("setupQueries")
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        assertFalse(file.exists())
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            for (text in texts) db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(text))
            db.version = 1
        }
    }

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun texts() = dao.observeAll().first().map { it.text }
}
