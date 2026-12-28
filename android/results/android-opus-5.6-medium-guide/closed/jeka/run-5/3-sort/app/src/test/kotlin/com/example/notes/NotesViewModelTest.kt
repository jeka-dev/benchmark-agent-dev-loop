package com.example.notes

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules on the notes, in plain JVM code. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = InMemoryNoteDao()
    private lateinit var viewModel: NotesViewModel
    private val observer = CoroutineScope(Dispatchers.Unconfined)

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = NotesViewModel(dao, InMemorySortOrderStore())
        observer.launch { viewModel.state.collect {} } // as the screen does
    }

    @After
    fun tearDown() {
        observer.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `adds the text without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores blank texts`() {
        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `a new note is not pinned`() {
        viewModel.add("One")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `pins only the given note, then unpins it`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())
        viewModel.togglePin(notes().first())
        assertEquals(listOf(newest, oldest), notes())
    }

    @Test
    fun `switches the order at each press, the newest first at the beginning`() {
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.add("Avocado")
        viewModel.togglePin(notes().last())
        assertEquals(listOf("Cherry", "apple", "Avocado", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("Cherry", "Avocado", "apple", "banana"), texts())
    }

    private fun state() = runBlocking { viewModel.state.filterNotNull().first() }

    private fun notes() = state().notes

    private fun texts() = notes().map { it.text }

    private class InMemorySortOrderStore : SortOrderStore {
        override val sortOrder = MutableStateFlow(SortOrder.NEWEST)

        override suspend fun switchToNext() = sortOrder.update { it.next() }
    }

    private class InMemoryNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun pinnedThenNewestFirst(): Flow<List<Note>> =
            notes.map { all -> all.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

        override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
