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

/** Phones hold databases created by former versions of the application: their notes must be kept. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `keeps the notes of version 1, not pinned`() = runBlocking {
        createVersion1("one", "two", "three")
        val database = NotesDatabase.open(context)
        try {
            val repository = NotesRepository(database.noteDao(), Settings.open(context))
            assertEquals(
                listOf(Note(3, "three"), Note(2, "two"), Note(1, "one")),
                repository.sortedNotes.first().notes,
            )
            repository.setPinned(Note(1, "one"), true)
            repository.add("four")
            assertEquals(listOf("one", "four", "three", "two"), repository.sortedNotes.first().notes.map { it.text })
        } finally {
            database.close()
        }
    }

    /** The statements are those Room generated for version 1. Never change them. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
