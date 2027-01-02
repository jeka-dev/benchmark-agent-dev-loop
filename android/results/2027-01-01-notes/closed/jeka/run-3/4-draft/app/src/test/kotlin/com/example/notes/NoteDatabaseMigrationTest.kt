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

@RunWith(AndroidJUnit4::class)
class NoteDatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Creates the database as version 1 of the application did: never change these statements. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    @Test
    fun `keeps the notes of version 1, not pinned, and can pin them`() = runBlocking {
        createVersion1("one", "two")
        val database = NoteDatabase.open(context)
        try {
            val repository = NoteRepository(database.noteDao(), SortOrderStore.open(context))
            assertEquals(listOf(Note(2, "two"), Note(1, "one")), repository.notes.first().notes)

            repository.togglePin(Note(1, "one"))
            repository.add("three")
            assertEquals(
                listOf(Note(1, "one", pinned = true), Note(3, "three"), Note(2, "two")),
                repository.notes.first().notes,
            )
        } finally {
            database.close()
        }
    }
}
