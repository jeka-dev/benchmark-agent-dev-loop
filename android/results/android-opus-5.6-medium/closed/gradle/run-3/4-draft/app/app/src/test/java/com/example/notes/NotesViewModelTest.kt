package com.example.notes

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The rules of the notes, on a real Room database. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var database: NotesDatabase
    private lateinit var viewModel: NotesViewModel

    /** The job sharing the notes, which never completes, unlike the writes. */
    private lateinit var permanentJobs: List<Job>

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java).build()
        val preferences = PreferenceDataStoreFactory.create(scope = storeScope) {
            File(folder.root, "settings.preferences_pb")
        }
        viewModel = NotesViewModel(database.noteDao(), SortOrderStore(preferences))
        permanentJobs = viewModelJobs()
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        storeScope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `there is no note at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note comes first`() {
        add("one")
        add("two")
        add("three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `a note loses its leading and trailing spaces only`() {
        assertTrue(add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is refused`() {
        assertFalse(add(""))
        assertFalse(add("   "))
        assertFalse(add(" \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deleting a note leaves the others, even with the same text`() {
        add("same")
        add("other")
        add("same")
        val newest = stored().first()

        viewModel.delete(newest)
        finishWrites()

        assertEquals(listOf("other", "same"), texts())
        assertFalse(newest in stored())
    }

    @Test
    fun `a note added after deleting the newest still comes first`() {
        add("one")
        add("two")
        viewModel.delete(stored().first())
        finishWrites()
        add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `a new note is not pinned`() {
        add("one")
        assertFalse(stored().single().pinned)
    }

    @Test
    fun `the pinned notes come first, the newest first in each group`() {
        listOf("one", "two", "three", "four", "five").forEach(::add)
        // The order of pinning does not matter, only the age of the notes.
        setPinned("four", true)
        setPinned("two", true)
        assertEquals(listOf("four", "two", "five", "three", "one"), texts())
        assertEquals(listOf("four", "two"), stored().filter { it.pinned }.map { it.text })
    }

    @Test
    fun `a new note comes after the pinned ones`() {
        add("one")
        add("two")
        setPinned("one", true)
        add("three")
        assertEquals(listOf("one", "three", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() {
        listOf("one", "two", "three").forEach(::add)
        setPinned("two", true)
        setPinned("two", false)
        assertEquals(listOf("three", "two", "one"), texts())
        assertFalse(stored().any { it.pinned })
    }

    @Test
    fun `a pinned note can be deleted`() {
        add("one")
        add("two")
        setPinned("one", true)
        viewModel.delete(stored().first())
        finishWrites()
        assertEquals(listOf("two"), texts())
    }

    @Test
    fun `the state exposes the stored notes`() = runBlocking {
        add("one")
        add("two")
        val shown = withTimeout(10_000) { viewModel.uiState.first { it.notes.size == 2 } }
        assertEquals(listOf("two", "one"), shown.notes.map { it.text })
    }

    @Test
    fun `the order switches between the newest first and A-Z`() {
        listOf("banana", "Cherry", "apple", "Date").forEach(::add)
        setPinned("banana", true)
        setPinned("Date", true)
        assertShown(SortOrder.NEWEST, "Date", "banana", "apple", "Cherry")

        switchSortOrder()
        assertShown(SortOrder.ALPHABETICAL, "banana", "Date", "apple", "Cherry")

        switchSortOrder()
        assertShown(SortOrder.NEWEST, "Date", "banana", "apple", "Cherry")
    }

    @Test
    fun `changes keep the A-Z order`() {
        add("b")
        add("d")
        switchSortOrder()
        add("C")
        assertShown(SortOrder.ALPHABETICAL, "b", "C", "d")
        setPinned("d", true)
        assertShown(SortOrder.ALPHABETICAL, "d", "b", "C")
        setPinned("d", false)
        assertShown(SortOrder.ALPHABETICAL, "b", "C", "d")
    }

    /** Waits for the state, as it follows the writes a little later. */
    private fun assertShown(sortOrder: SortOrder, vararg texts: String) = runBlocking {
        val expected = sortOrder to texts.toList()
        fun NotesUiState.shown() = this.sortOrder to notes.map { it.text }
        withTimeoutOrNull(5_000) { viewModel.uiState.first { it.shown() == expected } }
        assertEquals(expected, viewModel.uiState.value.shown())
    }

    private fun switchSortOrder() {
        viewModel.switchSortOrder()
        finishWrites()
    }

    private fun add(text: String): Boolean = viewModel.add(text).also { finishWrites() }

    private fun setPinned(text: String, pinned: Boolean) {
        viewModel.setPinned(stored().single { it.text == text }, pinned)
        finishWrites()
    }

    private fun finishWrites() = runBlocking {
        withTimeout(10_000) { viewModelJobs().filter { it !in permanentJobs }.joinAll() }
    }

    private fun viewModelJobs(): List<Job> =
        viewModel.viewModelScope.coroutineContext.job.children.toList()

    private fun stored(): List<Note> = runBlocking { database.noteDao().observeAll().first() }

    private fun texts(): List<String> = stored().map { it.text }
}
