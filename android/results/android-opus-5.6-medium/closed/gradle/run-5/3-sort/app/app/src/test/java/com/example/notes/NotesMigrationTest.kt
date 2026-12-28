package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Opens a database as the first version of the application left it on phones. */
@RunWith(AndroidJUnit4::class)
class NotesMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the notes of version 1 are kept, unpinned, and can be pinned`() = runBlocking {
        createVersion1(Note(3, "Old"), Note(7, "Recent"))

        val database = NotesDatabase.open(context)
        try {
            val dao = database.noteDao()
            assertEquals(listOf(Note(7, "Recent"), Note(3, "Old")), dao.observeAll().first())

            dao.setPinned(3, true)
            dao.insert(Note(text = "New"))
            assertEquals(
                listOf(Note(3, "Old", pinned = true), Note(8, "New"), Note(7, "Recent")),
                dao.observeAll().first(),
            )
        } finally {
            database.close()
        }
    }

    /** Follows the schema that Room exported for version 1. */
    private fun createVersion1(vararg notes: Note) {
        val schema = JSONObject(File("schemas/com.example.notes.NotesDatabase/1.json").readText())
            .getJSONObject("database")
        val table = schema.getJSONArray("entities").getJSONObject(0)
        val setup = schema.getJSONArray("setupQueries")
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", "notes"))
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            for (note in notes) {
                db.execSQL("INSERT INTO notes (id, text) VALUES (?, ?)", arrayOf<Any>(note.id, note.text))
            }
            db.version = 1
        }
    }
}
