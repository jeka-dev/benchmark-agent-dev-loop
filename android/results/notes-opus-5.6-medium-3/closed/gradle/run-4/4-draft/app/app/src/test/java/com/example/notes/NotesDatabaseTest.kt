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

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `the database is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note comes first, also after a deletion`() = runBlocking {
        add("one", "two")
        dao().deleteById(notes().first().id)
        add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `the notes are still there when the database is opened again`() = runBlocking {
        add("one", "two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }

    @Test
    fun `the pinned notes come first, and stay pinned when the database is opened again`() = runBlocking {
        add("one", "two", "three", "four")
        pin("one", "three")
        assertEquals(listOf("three", "one", "four", "two"), texts())

        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("three", "one", "four", "two"), texts())
        assertEquals(listOf("three", "one"), pinnedTexts())

        dao().setPinned(notes().first().id, false)
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    @Test
    fun `the notes of version 1 are kept, not pinned, and can be pinned`() = runBlocking {
        createVersion1("one", "two", "three")

        assertEquals(listOf("three", "two", "one"), texts())
        assertEquals(emptyList<String>(), pinnedTexts())

        pin("one")
        add("four")
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    /** Writes the file that version 1 of the application leaves on a phone, as described in schemas/.../1.json. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private fun dao() = database.noteDao()

    private suspend fun add(vararg texts: String) = texts.forEach { dao().insert(Note(text = it)) }

    private suspend fun pin(vararg texts: String) =
        notes().filter { it.text in texts }.forEach { dao().setPinned(it.id, true) }

    private suspend fun notes() = SortOrder.NEWEST.sort(dao().observeAll().first())

    private suspend fun texts() = notes().map { it.text }

    private suspend fun pinnedTexts() = notes().filter { it.pinned }.map { it.text }
}
