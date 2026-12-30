package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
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

/** The rules, in plain Kotlin: neither Android nor a database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `adds a note without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \t\n"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `exposes the newest note first`() = runBlocking {
        viewModel.add("one")
        viewModel.add("two")
        assertEquals(listOf("two", "one"), viewModel.notes.first { it.size == 2 }.map { it.text })
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("same")
        viewModel.add("same")
        val (newest, oldest) = dao.notes.value.sortedByDescending { it.id }
        viewModel.delete(newest)
        assertEquals(listOf(oldest), dao.notes.value)
    }

    @Test
    fun `a new note is not pinned`() {
        viewModel.add("one")
        assertFalse(dao.notes.value.single().pinned)
    }

    @Test
    fun `pins only the given note, then unpins it`() {
        viewModel.add("same")
        viewModel.add("same")
        val (first, second) = dao.notes.value
        viewModel.togglePinned(first)
        assertEquals(listOf(first.copy(pinned = true), second), dao.notes.value)
        viewModel.togglePinned(dao.notes.value.first())
        assertEquals(listOf(first, second), dao.notes.value)
    }

    private fun texts() = dao.notes.value.map { it.text }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> =
            notes.map { all -> all.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id }) }

        override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun deleteById(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
