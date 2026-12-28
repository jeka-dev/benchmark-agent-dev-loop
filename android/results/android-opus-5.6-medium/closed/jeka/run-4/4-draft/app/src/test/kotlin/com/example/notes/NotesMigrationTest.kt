package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The update of the application on phones that already hold notes. */
@RunWith(AndroidJUnit4::class)
class NotesMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Creates the database as version 1 of the application did, with the statements Room generated for it. */
    private fun createVersion1(vararg texts: String) {
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)",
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
    fun `keeps the notes of version 1, not pinned, and lets them be pinned`() = runBlocking {
        createVersion1("one", "two", "three")
        val database = NotesDatabase.open(context)
        val storeJob = Job()
        try {
            val repository = NotesRepository(
                database.noteDao(),
                SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + storeJob)),
            )
            val notes = repository.sortedNotes.first().notes
            assertEquals(listOf(Note(3, "three"), Note(2, "two"), Note(1, "one")), notes)

            repository.setPinned(notes.last(), true)
            repository.add("four")
            assertEquals(listOf("one", "four", "three", "two"), repository.sortedNotes.first().notes.map { it.text })
        } finally {
            database.close()
            storeJob.cancelAndJoin()
        }
    }
}
