package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real Room database, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `starts empty`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first and deletes by id`() = runBlocking {
        val dao = database.noteDao()
        listOf("same", "other", "same").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("same", "other", "same"), texts())
        dao.delete(dao.observePinnedThenNewestFirst().first().last().id)
        assertEquals(listOf("same", "other"), texts())
    }

    @Test
    fun `keeps the notes and their order when closed and opened again`() = runBlocking {
        database.noteDao().insert(Note(text = "one"))
        database.noteDao().insert(Note(text = "two"))
        reopen()
        assertEquals(listOf("two", "one"), texts())

        // A note added after the newest was deleted is still the newest.
        database.noteDao().delete(database.noteDao().observePinnedThenNewestFirst().first().first().id)
        reopen()
        database.noteDao().insert(Note(text = "three"))
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `keeps the notes pinned, before the others, when closed and opened again`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().setPinned(1, true)
        database.noteDao().setPinned(3, true)
        database.noteDao().setPinned(4, true)
        database.noteDao().setPinned(4, false)
        reopen()
        assertEquals(listOf("three", "one", "four", "two"), texts())
        assertEquals(
            listOf(true, true, false, false),
            database.noteDao().observePinnedThenNewestFirst().first().map { it.pinned },
        )
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        // The database as version 1 created it: see schemas/.../1.json.
        context.openOrCreateDatabase("notes.db", Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL)")
            it.execSQL("INSERT INTO notes (id, text) VALUES (3, 'old'), (7, 'recent')")
            it.version = 1
        }
        val dao = database.noteDao()
        assertEquals(
            listOf(Note(7, "recent", pinned = false), Note(3, "old", pinned = false)),
            dao.observePinnedThenNewestFirst().first(),
        )
        dao.setPinned(3, true)
        dao.insert(Note(text = "new"))
        assertEquals(listOf("old", "new", "recent"), texts())
    }

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun texts() = database.noteDao().observePinnedThenNewestFirst().first().map { it.text }
}
