package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
    fun `is empty at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runTest {
        insert("B", "C", "A")

        assertEquals(listOf("A", "C", "B"), texts())
    }

    @Test
    fun `a note added after deleting the newest is still the first`() = runTest {
        insert("Old", "Deleted")
        database.noteDao().delete(notes().first().id)
        insert("New")

        assertEquals(listOf("New", "Old"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() = runTest {
        insert("First", "Deleted", "Last")
        database.noteDao().delete(notes()[1].id)

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("Last", "First"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runTest {
        insert("A", "B", "C", "D")
        // B is pinned last, but D is newer.
        pin("D")
        pin("B")
        assertEquals(listOf("D", "B", "C", "A"), texts())

        insert("E")
        assertEquals(listOf("D", "B", "E", "C", "A"), texts())

        pin("D", pinned = false)
        assertEquals(listOf("B", "E", "D", "C", "A"), texts())
    }

    @Test
    fun `keeps the notes pinned when it is closed and opened again`() = runTest {
        insert("Pinned", "Other")
        pin("Pinned")

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("Pinned" to true, "Other" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runTest {
        createVersion1("First", "Second")

        assertEquals(
            listOf(Note(2, "Second", pinned = false), Note(1, "First", pinned = false)),
            notes(),
        )

        insert("Third")
        pin("First")
        assertEquals(listOf("First", "Third", "Second"), texts())
    }

    /** Creates the file as the version 1 of the application did: see schemas/…/1.json. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db")
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
            )
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun pin(text: String, pinned: Boolean = true) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    private suspend fun notes() = SortOrder.NEWEST.sort(database.noteDao().observeAll().first())

    private suspend fun texts() = notes().map { it.text }
}
