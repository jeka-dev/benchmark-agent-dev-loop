package com.example.notes

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesDatabaseTest {

    @Test
    fun `the notes are still there when the database is opened again`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()

        val before = NotesDatabase.open(context)
        before.noteDao().insert(Note(text = "one"))
        before.noteDao().insert(Note(text = "two"))
        before.noteDao().setPinned(id = 1, pinned = true)
        before.close()

        val after = NotesDatabase.open(context)
        val notes = after.noteDao().observeAll().first()
        after.close()

        assertEquals(listOf(Note(1, "one", pinned = true), Note(2, "two")), notes)
    }

    @Test
    fun `the notes of version 1 are kept, not pinned`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        createVersion1(context).use {
            it.execSQL("INSERT INTO notes (text) VALUES ('one'), ('two')")
        }

        val database = NotesDatabase.open(context)
        val dao = database.noteDao()
        val upgraded = dao.observeAll().first()
        dao.setPinned(id = 1, pinned = true)
        dao.insert(Note(text = "three"))
        val changed = dao.observeAll().first()
        database.close()

        assertEquals(listOf(Note(2, "two"), Note(1, "one")), upgraded)
        assertEquals(listOf(Note(1, "one", pinned = true), Note(3, "three"), Note(2, "two")), changed)
    }

    /** Creates the database as version 1 of the application did, from its exported schema. */
    private fun createVersion1(context: Context): SQLiteDatabase {
        val schema = JSONObject(File("schemas/${NotesDatabase::class.java.name}/1.json").readText())
            .getJSONObject("database")
        val database = context.openOrCreateDatabase("notes.db", Context.MODE_PRIVATE, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            database.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) database.execSQL(setup.getString(i))
        database.version = 1
        return database
    }
}
