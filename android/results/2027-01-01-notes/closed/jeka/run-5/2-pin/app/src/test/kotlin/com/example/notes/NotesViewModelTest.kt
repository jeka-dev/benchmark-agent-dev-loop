package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The rules, on a real Room database stored in a file. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NotesViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: NotesDatabase
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        start()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun start() {
        database = NotesDatabase.open(context)
        viewModel = NotesViewModel(database.noteDao())
    }

    private fun stored() = runBlocking { database.noteDao().observePinnedThenNewestFirst().first() }

    /** Waits until the view model exposes exactly these texts, in this order. */
    private fun awaitTexts(vararg texts: String) = runBlocking {
        withTimeout(10_000) { viewModel.notes.first { notes -> notes.map { it.text } == texts.toList() } }
    }

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<Note>(), stored())
    }

    @Test
    fun `adds a note without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        awaitTexts("Buy  milk")
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("   \n\t"))
        assertTrue(viewModel.add("After"))
        awaitTexts("After")
    }

    @Test
    fun `lists the newest first`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        awaitTexts("Second", "First")
        viewModel.add("Third")
        awaitTexts("Third", "Second", "First")
    }

    @Test
    fun `a note added after deleting the newest is still first`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        viewModel.delete(awaitTexts("Second", "First").first())
        awaitTexts("First")
        viewModel.add("Third")
        awaitTexts("Third", "First")
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        awaitTexts("Same")
        viewModel.add("Same")
        val (newest, oldest) = awaitTexts("Same", "Same")
        viewModel.delete(newest)
        awaitTexts("Same")
        assertEquals(listOf(oldest), stored())
    }

    @Test
    fun `notes are still there after a restart`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        awaitTexts("Second", "First")

        database.close()
        start()

        awaitTexts("Second", "First")
    }

    private fun addAll(vararg texts: String) = texts.forEachIndexed { index, text ->
        viewModel.add(text)
        awaitTexts(*texts.take(index + 1).reversed().toTypedArray())
    }

    private fun setPinned(text: String, pinned: Boolean) =
        viewModel.setPinned(stored().single { it.text == text }, pinned)

    @Test
    fun `a new note is not pinned`() {
        addAll("First")
        assertFalse(stored().single().pinned)
    }

    @Test
    fun `pinned notes come first, the newest first in each group`() {
        addAll("A", "B", "C", "D")
        // Pinned in this order, to check that the order of pinning does not matter
        setPinned("C", true)
        awaitTexts("C", "D", "B", "A")
        setPinned("A", true)
        awaitTexts("C", "A", "D", "B")
        assertEquals(listOf(true, true, false, false), stored().map { it.pinned })

        viewModel.add("E")
        awaitTexts("C", "A", "E", "D", "B")
    }

    @Test
    fun `an unpinned note goes back to its place`() {
        addAll("A", "B", "C")
        setPinned("A", true)
        awaitTexts("A", "C", "B")
        setPinned("A", false)
        awaitTexts("C", "B", "A")
    }

    @Test
    fun `a pinned note can be deleted`() {
        addAll("A", "B")
        setPinned("A", true)
        viewModel.delete(awaitTexts("A", "B").first())
        awaitTexts("B")
    }

    @Test
    fun `a note stays pinned after a restart`() {
        addAll("A", "B")
        setPinned("A", true)
        awaitTexts("A", "B")

        database.close()
        start()

        awaitTexts("A", "B")
        assertEquals(listOf(true, false), stored().map { it.pinned })
    }

    @Test
    fun `the notes of version 1 are kept, not pinned`() {
        database.close()
        context.deleteDatabase("notes.db")
        // What Room created in version 1.0.0 of the application
        val file = context.getDatabasePath("notes.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            db.execSQL("INSERT INTO notes (id, text) VALUES (3, 'Old'), (7, 'Recent')")
            db.version = 1
        }

        start()

        assertEquals(listOf(Note(7, "Recent", false), Note(3, "Old", false)), stored())
        setPinned("Old", true)
        awaitTexts("Old", "Recent")
        viewModel.add("New")
        awaitTexts("Old", "New", "Recent")
    }
}
