package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
        viewModel = NotesViewModel(dao)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun loadedNotes() = viewModel.notes.first { it != null }!!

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
