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

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    @Test
    fun `starts empty`() = withDatabase { assertEquals(emptyList<String>(), it.texts()) }

    @Test
    fun `lists the newest first, and deletes by id`() = withDatabase { dao ->
        listOf("same", "other", "same").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("same", "other", "same"), dao.texts())

        dao.delete(dao.all().first().id)
        assertEquals(listOf("other", "same"), dao.texts())
    }

    @Test
    fun `keeps the notes when closed and opened again`() {
        withDatabase { dao -> listOf("one", "two").forEach { dao.insert(Note(text = it)) } }
        withDatabase { dao -> assertEquals(listOf("two", "one"), dao.texts()) }
    }

    @Test
    fun `lists the pinned first, and keeps them pinned when closed and opened again`() {
        withDatabase { dao ->
            listOf("one", "two", "three", "four").forEach { dao.insert(Note(text = it)) }
            listOf("three", "one", "two").forEach { dao.setPinned(dao.id(it), true) }
            dao.setPinned(dao.id("two"), false)
        }
        withDatabase { dao ->
            assertEquals(listOf("three", "one", "four", "two"), dao.texts())
            assertEquals(listOf(true, true, false, false), dao.all().map { it.pinned })
        }
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("one", "two")
        withDatabase { dao ->
            assertEquals(
                listOf(Note(id = 2, text = "two", pinned = false), Note(id = 1, text = "one", pinned = false)),
                dao.all(),
            )
            dao.setPinned(1, true)
            dao.insert(Note(text = "three"))
            assertEquals(listOf("one", "three", "two"), dao.texts())
        }
    }

    /** The database as the version 1 of the application created it: do not change it with the entities. */
    private fun createVersion1(vararg texts: String) {
        val file = ApplicationProvider.getApplicationContext<Context>().getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private suspend fun NoteDao.id(text: String) = all().single { it.text == text }.id

    private suspend fun NoteDao.all() = SortOrder.NEWEST.sort(observeAll().first())

    private suspend fun NoteDao.texts() = all().map { it.text }

    private fun withDatabase(block: suspend (NoteDao) -> Unit) {
        val database = NotesDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { block(database.noteDao()) }
        } finally {
            database.close()
        }
    }
}
