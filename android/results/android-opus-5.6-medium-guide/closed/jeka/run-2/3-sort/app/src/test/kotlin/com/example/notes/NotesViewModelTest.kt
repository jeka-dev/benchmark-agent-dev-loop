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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules, in plain JVM code. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, FakeSortOrderStore())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `adds the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Other")
        viewModel.add("Same")
        viewModel.delete(dao.notes.value.last())
        assertEquals(listOf(1L, 2L), dao.notes.value.map { it.id })
    }

    @Test
    fun `pins then unpins only the given note`() {
        viewModel.add("First")
        viewModel.add("Second")
        assertEquals(listOf(false, false), pins())
        viewModel.togglePin(dao.notes.value.first())
        assertEquals(listOf(true, false), pins())
        viewModel.togglePin(dao.notes.value.first())
        assertEquals(listOf(false, false), pins())
    }

    private fun pins() = dao.notes.value.map { it.pinned }

    private fun texts() = dao.notes.value.map { it.text }

    @Test
    fun `exposes the notes of the database`() = runBlocking {
        viewModel.add("First")
        viewModel.add("Second")
        assertEquals(listOf("Second", "First"), viewModel.state.first { it?.notes?.size == 2 }!!.notes.map { it.text })
    }

    @Test
    fun `gives the notes in the chosen order, newest at first`() = runBlocking {
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }
        viewModel.togglePin(dao.notes.value.first { it.text == "Cherry" })
        assertEquals(listOf("Cherry", "apple", "banana"), shown(SortOrder.NEWEST))

        viewModel.togglePin(dao.notes.value.first { it.text == "banana" })
        viewModel.toggleSortOrder()
        assertEquals(listOf("banana", "Cherry", "apple"), shown(SortOrder.ALPHABETICAL))
        viewModel.toggleSortOrder()
        assertEquals(listOf("Cherry", "banana", "apple"), shown(SortOrder.NEWEST))
    }

    private suspend fun shown(expected: SortOrder): List<String> {
        val state = viewModel.state.first { it != null }!!
        assertEquals(expected, state.sortOrder)
        return state.notes.map { it.text }
    }

    private class FakeSortOrderStore : SortOrderStore {
        override val sortOrder = MutableStateFlow(SortOrder.NEWEST)

        override suspend fun toggle() {
            sortOrder.value = sortOrder.value.next()
        }
    }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) {
            notes.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(id: Long) {
            notes.value = notes.value.filterNot { it.id == id }
        }
    }
}
