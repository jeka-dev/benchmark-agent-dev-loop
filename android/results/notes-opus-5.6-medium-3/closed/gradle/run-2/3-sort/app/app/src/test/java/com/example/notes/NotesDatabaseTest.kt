package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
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
    fun `lists the newest first, also after the newest was deleted`() = runTest {
        for (text in listOf("b", "c", "a")) insert(text)
        assertEquals(listOf("a", "c", "b"), texts())

        database.noteDao().delete(notes().first().id)
        insert("d")
        assertEquals(listOf("d", "c", "b"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() = runTest {
        for (text in listOf("first", "deleted", "last")) insert(text)
        database.noteDao().delete(notes().single { it.text == "deleted" }.id)

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("last", "first"), texts())
    }

    @Test
    fun `keeps the notes pinned when it is closed and opened again`() = runTest {
        for (text in listOf("a", "b", "c", "d")) insert(text)
        for (text in listOf("c", "a", "b")) setPinned(text, true)
        setPinned("b", false)

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("c", "a", "d", "b"), texts())
        assertEquals(listOf("c", "a"), notes().filter { it.pinned }.map { it.text })
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() = runTest {
        createVersion1("first", "second")

        assertEquals(
            listOf(Note(id = 2, text = "second"), Note(id = 1, text = "first")),
            notes(),
        )
        setPinned("first", true)
        insert("third")
        assertEquals(listOf("first", "third", "second"), texts())
    }

    /** Creates the database as version 1 of the application did, from its exported schema. */
    private fun createVersion1(vararg texts: String) {
        val schema = JSONObject(File("schemas/com.example.notes.NotesDatabase/1.json").readText())
            .getJSONObject("database")
        val table = schema.getJSONArray("entities").getJSONObject(0)
        val setup = schema.getJSONArray("setupQueries")
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            for (text in texts) db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(text))
            db.version = 1
        }
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)

    private suspend fun insert(text: String) = database.noteDao().insert(Note(text = text))

    private suspend fun notes() = database.noteDao().observeAll().first().sortedIn(SortOrder.NEWEST)

    private suspend fun texts() = notes().map { it.text }
}
