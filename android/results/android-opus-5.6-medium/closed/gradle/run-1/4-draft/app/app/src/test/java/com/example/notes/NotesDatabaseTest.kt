package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SortOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the JVM, against a real SQLite database file, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun notes() = SortOrder.NEWEST.sort(database.noteDao().observeAll().first())

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes one note`() = runBlocking {
        insert("Same", "Same", "Other")
        val before = notes()
        database.noteDao().deleteById(before[1].id)
        assertEquals(listOf(before[0], before[2]), notes())
    }

    @Test
    fun `keeps the notes and their order when reopened`() = runBlocking {
        insert("one", "two", "three")
        database.noteDao().deleteById(notes().first().id)
        reopen()
        assertEquals(listOf("two", "one"), texts())
        insert("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        insert("a", "b", "c", "d")
        // The order of pinning does not matter.
        setPinned("c", true)
        setPinned("a", true)
        assertEquals(listOf("c", "a", "d", "b"), texts())
        insert("e")
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())
        setPinned("c", false)
        assertEquals(listOf("a", "e", "d", "c", "b"), texts())
    }

    @Test
    fun `keeps the notes pinned when reopened`() = runBlocking {
        insert("a", "b")
        setPinned("a", true)
        val before = notes()
        reopen()
        assertEquals(before, notes())
        assertEquals(listOf(true, false), notes().map { it.pinned })
    }

    @Test
    fun `keeps the notes of the version without pins`() = runBlocking {
        // The statements are those of schemas/com.example.notes.data.NotesDatabase/1.json
        val file = context.getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            old.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            old.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            old.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Buy milk'), (7, 'Call Bob')")
            old.version = 1
        }

        assertEquals(listOf(Note(7, "Call Bob"), Note(3, "Buy milk")), notes())

        setPinned("Buy milk", true)
        insert("New")
        assertEquals(listOf("Buy milk", "New", "Call Bob"), texts())
    }
}
