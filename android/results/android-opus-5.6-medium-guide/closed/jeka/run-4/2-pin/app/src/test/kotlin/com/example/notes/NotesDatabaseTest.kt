package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `keeps the notes, the newest first, when it is closed and opened again`() {
        withDao { dao ->
            assertEquals(emptyList<Note>(), dao.pinnedThenNewestFirst().first())
            listOf("one", "two", "three").forEach { dao.insert(Note(text = it)) }
        }
        withDao { dao ->
            assertEquals(listOf("three", "two", "one"), dao.pinnedThenNewestFirst().first().map { it.text })
        }
    }

    @Test
    fun `a deleted note does not come back, and its id is not reused`() {
        withDao { dao ->
            listOf("one", "two").forEach { dao.insert(Note(text = it)) }
            dao.delete(dao.pinnedThenNewestFirst().first().first().id)
        }
        withDao { dao ->
            dao.insert(Note(text = "three"))
            assertEquals(listOf(Note(3, "three"), Note(1, "one")), dao.pinnedThenNewestFirst().first())
        }
    }

    @Test
    fun `keeps the pinned notes first when it is closed and opened again`() {
        withDao { dao ->
            listOf("one", "two", "three", "four").forEach { dao.insert(Note(text = it)) }
            listOf(3L, 1L, 2L).forEach { dao.setPinned(it, true) }
            dao.setPinned(2, false)
        }
        withDao { dao ->
            assertEquals(
                listOf(Note(3, "three", true), Note(1, "one", true), Note(4, "four"), Note(2, "two")),
                dao.pinnedThenNewestFirst().first(),
            )
        }
    }

    @Test
    fun `keeps the notes of version 1, which had no pinned notes`() {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL("CREATE TABLE `note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            v1.execSQL("INSERT INTO note (text) VALUES ('one'), ('two')")
            v1.version = 1
        }
        withDao { dao ->
            assertEquals(listOf(Note(2, "two"), Note(1, "one")), dao.pinnedThenNewestFirst().first())
            dao.setPinned(1, true)
            assertEquals(listOf(Note(1, "one", true), Note(2, "two")), dao.pinnedThenNewestFirst().first())
        }
    }

    private fun withDao(block: suspend (NoteDao) -> Unit) {
        val database = NotesDatabase.open(context)
        try {
            runBlocking { block(database.noteDao()) }
        } finally {
            database.close()
        }
    }
}
