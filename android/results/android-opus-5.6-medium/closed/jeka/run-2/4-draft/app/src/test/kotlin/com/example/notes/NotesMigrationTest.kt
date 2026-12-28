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

/** The update of the application on a phone that already holds notes. */
@RunWith(AndroidJUnit4::class)
class NotesMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Creates the database as the version 1 did: see schemas/com.example.notes.NotesDatabase/1.json. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`text` TEXT NOT NULL, `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)",
            )
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                    "VALUES(42, '676de143168f787ba883a93e2777812b')",
            )
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    @Test
    fun keepsTheNotesOfVersion1Unpinned() = runBlocking {
        createVersion1("one", "two")
        val database = NotesDatabase.open(context)
        try {
            val repository = NotesRepository(database.noteDao(), SortOrderStore.open(context))
            assertEquals(listOf(Note("two", 2), Note("one", 1)), repository.sortedNotes.first().notes)

            repository.setPinned(Note("one", 1), true)
            repository.add("three")
            assertEquals(
                listOf(Note("one", 1, pinned = true), Note("three", 3), Note("two", 2)),
                repository.sortedNotes.first().notes,
            )
        } finally {
            database.close()
        }
    }
}
