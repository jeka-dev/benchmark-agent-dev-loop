package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, SortOrderStore(FakePreferences()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun loadedNotes() = viewModel.state.first { it != null }!!.notes

    @Test
    fun `there are no notes at first`() = runTest {
        assertEquals(emptyList<Note>(), loadedNotes())
    }

    @Test
    fun `adding trims the text`() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), loadedNotes().map { it.text })
    }

    @Test
    fun `adding a blank text does nothing`() = runTest {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<Note>(), loadedNotes())
    }

    @Test
    fun `deleting removes only that note, even among identical texts`() = runTest {
        repeat(3) { viewModel.add("Same") }
        val before = loadedNotes()

        viewModel.delete(before[1])

        assertEquals(listOf(before[0], before[2]), dao.observeAll().first())
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        viewModel.add("Buy milk")
        assertFalse(loadedNotes().single().pinned)
    }

    @Test
    fun `toggling pins only that note, then unpins it`() = runTest {
        repeat(3) { viewModel.add("Same") }
        val before = loadedNotes()

        viewModel.togglePinned(before[1])
        val pinned = before[1].copy(pinned = true)
        assertEquals(listOf(pinned, before[0], before[2]), dao.observeAll().first())

        viewModel.togglePinned(pinned)
        assertEquals(before, dao.observeAll().first())
    }

    /** Collects the state as the screen does, so that it is kept up to date. */
    private fun TestScope.shown(): NotesState {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel.state.value!!
    }

    private fun NotesState.texts() = notes.map { it.text }

    @Test
    fun `the order is the newest first, until it is toggled, and again after`() = runTest {
        listOf("b", "c", "a").forEach { viewModel.add(it) }
        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("a", "c", "b"), shown().texts())

        viewModel.toggleSortOrder()
        assertEquals(SortOrder.A_TO_Z, shown().sortOrder)
        assertEquals(listOf("a", "b", "c"), shown().texts())

        viewModel.toggleSortOrder()
        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("a", "c", "b"), shown().texts())
    }

    @Test
    fun `changes to the notes follow the chosen order`() = runTest {
        viewModel.toggleSortOrder()
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }
        assertEquals(listOf("apple", "banana", "Cherry"), shown().texts())

        viewModel.togglePinned(shown().notes.last())
        assertEquals(listOf("Cherry", "apple", "banana"), shown().texts())

        viewModel.add("Avocado")
        assertEquals(listOf("Cherry", "apple", "Avocado", "banana"), shown().texts())
    }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll() = notes.map { list ->
        list.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
    }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) = notes.update { list ->
        list.map { if (it.id == id) it.copy(pinned = pinned) else it }
    }

    override suspend fun delete(id: Long) = notes.update { list -> list.filter { it.id != id } }
}

private class FakePreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        transform(data.value).also { data.value = it }
}
