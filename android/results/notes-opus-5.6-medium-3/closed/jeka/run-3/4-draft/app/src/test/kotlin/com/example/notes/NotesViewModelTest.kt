package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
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

/** The rules of the notes, with an in-memory DAO. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll() = notes
        override suspend fun insert(note: Note) {
            notes.value = listOf(note.copy(id = ++lastId)) + notes.value
        }
        override suspend fun setPinned(id: Long, pinned: Boolean) {
            notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }
        override suspend fun delete(id: Long) {
            notes.value = notes.value.filterNot { it.id == id }
        }
    }

    private class FakeSettings : SettingsStore {
        override val sortOrder = MutableStateFlow(SortOrder.NEWEST)
        override suspend fun switchSortOrder() {
            sortOrder.value = sortOrder.value.next()
        }
    }

    private val dao = FakeNoteDao()
    private val settings = FakeSettings()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, settings)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun texts() = dao.notes.value.map { it.text }

    @Test
    fun `exposes the stored notes`() = runBlocking {
        viewModel.add("one")
        assertEquals(listOf("one"), viewModel.state.filterNotNull().first().notes.map { it.text })
    }

    @Test
    fun `adds the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `adds nothing when the text is blank`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("same")
        viewModel.add("same")
        val (newest, oldest) = dao.notes.value
        viewModel.delete(newest)
        assertEquals(listOf(oldest), dao.notes.value)
    }

    @Test
    fun `adds notes that are not pinned`() {
        viewModel.add("one")
        assertFalse(dao.notes.value.single().pinned)
    }

    @Test
    fun `pins only the given note, then unpins it`() {
        viewModel.add("same")
        viewModel.add("same")
        val (newest, oldest) = dao.notes.value
        viewModel.togglePinned(oldest)
        assertEquals(listOf(newest, oldest.copy(pinned = true)), dao.notes.value)
        viewModel.togglePinned(oldest.copy(pinned = true))
        assertEquals(listOf(newest, oldest), dao.notes.value)
    }

    @Test
    fun `switches between the newest first and the alphabetical order`() = runBlocking {
        listOf("b", "C", "a").forEach { viewModel.add(it) }
        suspend fun shown() = viewModel.state.filterNotNull().first { it.sortOrder == settings.sortOrder.value }

        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("a", "C", "b"), shown().notes.map { it.text })
        viewModel.switchSortOrder()
        assertEquals(SortOrder.A_TO_Z, shown().sortOrder)
        assertEquals(listOf("a", "b", "C"), shown().notes.map { it.text })
        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("a", "C", "b"), shown().notes.map { it.text })
    }
}
