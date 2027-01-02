package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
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

/** The rules, on a real Room database and a real DataStore, stored in files. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NotesViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: NotesDatabase
    private lateinit var settingsScope: CoroutineScope
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        start()
    }

    @After
    fun tearDown() {
        stop()
        Dispatchers.resetMain()
    }

    private fun start() {
        database = NotesDatabase.open(context)
        settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        viewModel = NotesViewModel(database.noteDao(), SortOrderStore.open(context, settingsScope))
    }

    private fun stop() {
        viewModel.viewModelScope.cancel()
        runBlocking { settingsScope.coroutineContext.job.cancelAndJoin() }
        database.close()
    }

    private fun stored() = runBlocking { database.noteDao().observePinnedThenNewestFirst().first() }

    /** Waits until the view model exposes exactly these texts, in this order. */
    private fun awaitTexts(vararg texts: String) = runBlocking {
        withTimeout(10_000) { viewModel.uiState.filterNotNull().first { it.texts() == texts.toList() }.notes }
    }

    private fun NotesUiState.texts() = notes.map { it.text }

    private fun awaitOrder(order: SortOrder) = runBlocking {
        withTimeout(10_000) { viewModel.uiState.filterNotNull().first { it.sortOrder == order } }
    }

    private fun switchTo(order: SortOrder): List<String> {
        viewModel.switchSortOrder()
        return awaitOrder(order).texts()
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

        stop()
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

        stop()
        start()

        awaitTexts("A", "B")
        assertEquals(listOf(true, false), stored().map { it.pinned })
    }

    @Test
    fun `the notes of version 1 are kept, not pinned`() {
        stop()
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

    @Test
    fun `the order is the newest first by default`() {
        addAll("A", "C", "B")
        assertEquals(listOf("B", "C", "A"), awaitOrder(SortOrder.NEWEST).texts())
    }

    @Test
    fun `each switch alternates between the newest first and the alphabetical order, ignoring case`() {
        addAll("banana", "Cherry", "apple", "Date")
        assertEquals(listOf("apple", "banana", "Cherry", "Date"), switchTo(SortOrder.ALPHABETICAL))
        assertEquals(listOf("Date", "apple", "Cherry", "banana"), switchTo(SortOrder.NEWEST))
        assertEquals(listOf("apple", "banana", "Cherry", "Date"), switchTo(SortOrder.ALPHABETICAL))
    }

    @Test
    fun `two quick switches come back to the same order`() {
        addAll("B", "A", "C")
        switchTo(SortOrder.ALPHABETICAL)
        viewModel.switchSortOrder()
        viewModel.switchSortOrder()
        viewModel.add("D")
        awaitTexts("A", "B", "C", "D")
    }

    @Test
    fun `pinned notes come first in alphabetical order too`() {
        addAll("b", "D", "a", "C")
        setPinned("D", true)
        awaitTexts("D", "C", "a", "b")
        setPinned("b", true)
        awaitTexts("D", "b", "C", "a")
        assertEquals(listOf("b", "D", "a", "C"), switchTo(SortOrder.ALPHABETICAL))

        viewModel.add("B2")
        awaitTexts("b", "D", "a", "B2", "C")
    }

    @Test
    fun `accented letters are next to the plain ones`() {
        addAll("Zoo", "école", "Fig", "Eat")
        assertEquals(listOf("Eat", "école", "Fig", "Zoo"), switchTo(SortOrder.ALPHABETICAL))
    }

    @Test
    fun `texts that differ only by case are the newest first in alphabetical order`() {
        addAll("milk", "Milk", "MILK", "a")
        assertEquals(listOf("a", "MILK", "Milk", "milk"), switchTo(SortOrder.ALPHABETICAL))
    }

    @Test
    fun `the order is kept after a restart`() {
        addAll("A", "B")
        switchTo(SortOrder.ALPHABETICAL)
        stop()
        start()
        assertEquals(listOf("A", "B"), awaitOrder(SortOrder.ALPHABETICAL).texts())

        switchTo(SortOrder.NEWEST)
        stop()
        start()
        assertEquals(listOf("B", "A"), awaitOrder(SortOrder.NEWEST).texts())
    }
}
