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

/** The real Room database, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private suspend fun texts() = database.noteDao().observeOrdered().first().map { it.text }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @Test
    fun startsEmpty() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun listsTheNewestFirst() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun aNoteAddedAfterDeletingTheNewestIsStillFirst() = runBlocking {
        insert("one", "two")
        val newest = database.noteDao().observeOrdered().first().first()
        database.noteDao().delete(newest.id)
        insert("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun keepsTheNotesWhenReopened() = runBlocking {
        insert("one", "two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) {
        val note = database.noteDao().observeOrdered().first().single { it.text == text }
        database.noteDao().setPinned(note.id, pinned)
    }

    @Test
    fun listsThePinnedNotesFirstThenTheNewestFirstInEachGroup() = runBlocking {
        insert("1", "2", "3", "4", "5")
        // Pinned in this order on purpose: the order of pinning does not count.
        setPinned("4", true)
        setPinned("2", true)
        assertEquals(listOf("4", "2", "5", "3", "1"), texts())

        insert("6")
        assertEquals(listOf("4", "2", "6", "5", "3", "1"), texts())

        setPinned("4", false)
        assertEquals(listOf("2", "6", "5", "4", "3", "1"), texts())
    }

    @Test
    fun keepsThePinWhenReopened() = runBlocking {
        insert("one", "two")
        setPinned("one", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(
            listOf("one" to true, "two" to false),
            database.noteDao().observeOrdered().first().map { it.text to it.pinned },
        )
    }

    @Test
    fun keepsTheNotesOfVersion1Unpinned() = runBlocking {
        createVersion1Database("one", "two", "three")
        assertEquals(
            listOf(Note(3, "three"), Note(2, "two"), Note(1, "one")),
            database.noteDao().observeOrdered().first(),
        )
        setPinned("one", true)
        insert("four")
        assertEquals(listOf("one", "four", "three", "two"), texts())
    }

    /** Writes the file that version 1 of the application left, as in schemas/.../1.json. */
    private fun createVersion1Database(vararg texts: String) {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            for (text in texts) db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(text))
            db.version = 1
        }
    }
}
