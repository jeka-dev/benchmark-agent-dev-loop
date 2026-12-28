package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Tests that the notes held by phones are kept when they get a new version of the application. */
@RunWith(AndroidJUnit4::class)
class NotesMigrationTest {

    private val context = getApplicationContext<Context>()

    /** Creates the database as version 1 did, with the statements Room generated for it. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`text` TEXT NOT NULL, `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)"
            )
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                    "VALUES(42, '676de143168f787ba883a93e2777812b')"
            )
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    @Test
    fun `keeps the notes of version 1, not pinned, and lets pin them`() = runBlocking {
        createVersion1("one", "two", "three")
        val database = NotesDatabase.open(context)
        try {
            val repository = NotesRepository(database.notes())
            val notes = repository.notes.first()
            assertEquals(listOf(Note("three", 3), Note("two", 2), Note("one", 1)), notes)

            repository.setPinned(notes.last(), true)
            repository.add("four")
            assertEquals(listOf("one", "four", "three", "two"), repository.notes.first().map { it.text })
        } finally {
            database.close()
        }
    }
}
