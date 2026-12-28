package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules of the notes, without any Android class. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = InMemoryNoteDao()
    private val sortOrderStore = InMemorySortOrderStore()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, sortOrderStore)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds a note without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        listOf("same", "other", "same").forEach(viewModel::add)
        viewModel.delete(notes().first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `an added note is not pinned`() {
        viewModel.add("one")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `lists the pinned notes, then the others, the newest first in each group`() {
        listOf("one", "two", "three", "four").forEach(viewModel::add)
        togglePin("three")
        togglePin("one")
        assertEquals(listOf("three", "one", "four", "two"), texts())

        viewModel.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() {
        listOf("one", "two", "three").forEach(viewModel::add)
        togglePin("two")
        assertEquals(listOf("two", "three", "one"), texts())
        togglePin("two")
        assertEquals(listOf("three", "two", "one"), texts())
        assertTrue(notes().none { it.pinned })
    }

    private fun togglePin(text: String) = viewModel.togglePin(notes().single { it.text == text })

    @Test
    fun `switches between the newest first and the alphabetical order`() {
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `in alphabetical order, added and pinned notes take their place`() {
        viewModel.switchSortOrder()
        listOf("delta", "Bravo", "charlie").forEach(viewModel::add)
        togglePin("delta")
        togglePin("charlie")
        viewModel.add("alpha")
        assertEquals(listOf("charlie", "delta", "alpha", "Bravo"), texts())
    }

    /** The state of the screen, once it reflects what is stored. */
    private fun state() = runBlocking {
        val stored = dao.notes().first().toSet()
        val order = sortOrderStore.sortOrder.first()
        withTimeout(5_000) { viewModel.state.first { it.notes.toSet() == stored && it.sortOrder == order } }
    }

    private fun notes() = state().notes

    private fun texts() = notes().map { it.text }
}

private class InMemoryNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun notes(): Flow<List<Note>> = notes

    override suspend fun insert(note: Note) {
        notes.value += note.copy(id = ++lastId)
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
    }

    override suspend fun delete(id: Long) {
        notes.value = notes.value.filter { it.id != id }
    }
}

private class InMemorySortOrderStore : SortOrderStore {
    override val sortOrder = MutableStateFlow(SortOrder.NEWEST)

    override suspend fun switch() {
        sortOrder.value = sortOrder.value.next()
    }
}
