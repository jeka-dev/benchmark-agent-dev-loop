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

/** Runs the real Room database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    private suspend fun texts() = dao.observeAll().first().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `returns the newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes only the given note`() = runBlocking {
        repeat(2) { dao.insert(Note(text = "same")) }
        val (newest, oldest) = dao.observeAll().first()
        dao.delete(newest.id)
        assertEquals(listOf(oldest), dao.observeAll().first())
    }

    @Test
    fun `returns the pinned notes first, the newest first in each group`() = runBlocking {
        listOf("a", "b", "c", "d").forEach { dao.insert(Note(text = it)) }
        val ids = dao.observeAll().first().associate { it.text to it.id }
        // The order in which the notes are pinned does not matter
        dao.setPinned(ids.getValue("c"), true)
        dao.setPinned(ids.getValue("a"), true)
        assertEquals(listOf("c", "a", "d", "b"), texts())
        dao.setPinned(ids.getValue("c"), false)
        assertEquals(listOf("a", "d", "c", "b"), texts())
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            // As created by version 1 of the application
            it.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL)")
            it.execSQL("INSERT INTO notes (text) VALUES ('old'), ('new')")
            it.version = 1
        }
        assertEquals(listOf(Note(2, "new"), Note(1, "old")), dao.observeAll().first())
        dao.setPinned(1, true)
        assertEquals(listOf("old", "new"), texts())
    }

    @Test
    fun `keeps a note pinned when closed and opened again`() = runBlocking {
        dao.insert(Note(text = "pinned"))
        dao.setPinned(dao.observeAll().first().single().id, true)
        dao.insert(Note(text = "other"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("pinned" to true, "other" to false), dao.observeAll().first().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        dao.insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }
}
