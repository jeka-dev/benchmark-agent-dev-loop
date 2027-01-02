package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules on the notes, without any Android class. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private val dataStore = FakeDataStore()
    private val screen = CoroutineScope(UnconfinedTestDispatcher())
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, SortOrderStore(dataStore))
        screen.launch { viewModel.state.collect {} }
    }

    @After
    fun tearDown() {
        screen.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even if another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `pins then unpins only the given note, even if another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        assertFalse(newest.pinned || oldest.pinned)

        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())

        viewModel.togglePin(oldest.copy(pinned = true))
        assertEquals(listOf(newest, oldest), notes())
    }

    @Test
    fun `sorts by newest at first, then each press switches the order`() {
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, viewModel.state.value.sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.toggleSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, viewModel.state.value.sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.toggleSortOrder()
        assertEquals(SortOrder.NEWEST, viewModel.state.value.sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `the pinned notes come first, in the chosen order too`() {
        listOf("delta", "Bravo", "alpha", "Charlie").forEach(viewModel::add)
        notes().filter { it.text == "delta" || it.text == "Bravo" }.forEach(viewModel::togglePin)
        assertEquals(listOf("Bravo", "delta", "Charlie", "alpha"), texts())

        viewModel.toggleSortOrder()
        assertEquals(listOf("Bravo", "delta", "alpha", "Charlie"), texts())

        viewModel.add("able")
        assertEquals(listOf("Bravo", "delta", "able", "alpha", "Charlie"), texts())
    }

    private fun notes() = viewModel.state.value.notes

    private fun texts() = notes().map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun pinnedThenNewestFirst(): Flow<List<Note>> =
        notes.map { all -> all.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { all -> all.filterNot { it.id == id } }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}
