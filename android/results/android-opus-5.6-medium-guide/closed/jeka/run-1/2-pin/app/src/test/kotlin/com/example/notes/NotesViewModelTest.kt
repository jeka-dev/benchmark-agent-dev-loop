package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private class FakeNoteDao : NoteDao {
        val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun pinnedThenNewestFirst(): Flow<List<Note>> =
            stored.map { it.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

        override suspend fun insert(note: Note) {
            stored.value += note.copy(id = ++lastId)
        }

        override suspend fun delete(id: Long) {
            stored.value = stored.value.filter { it.id != id }
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            stored.value = stored.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }
    }

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun storedTexts() = dao.stored.value.map(Note::text)

    @Test
    fun addTrimsTheText() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), storedTexts())
    }

    @Test
    fun addIgnoresBlankText() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t"))
        assertEquals(emptyList<String>(), storedTexts())
    }

    @Test
    fun deleteRemovesOnlyThatNoteEvenWithTheSameText() {
        viewModel.add("Same")
        viewModel.add("Same")
        viewModel.delete(dao.stored.value.first())
        assertEquals(listOf(2L), dao.stored.value.map(Note::id))
    }

    @Test
    fun aNewNoteIsNotPinned() {
        viewModel.add("a")
        assertFalse(dao.stored.value.single().pinned)
    }

    @Test
    fun togglePinPinsThenUnpinsOnlyThatNote() {
        viewModel.add("Same")
        viewModel.add("Same")
        viewModel.togglePin(dao.stored.value.first())
        assertEquals(listOf(true, false), dao.stored.value.map(Note::pinned))
        viewModel.togglePin(dao.stored.value.first())
        assertEquals(listOf(false, false), dao.stored.value.map(Note::pinned))
    }

    @Test
    fun notesAreExposedNewestFirst() = runBlocking {
        viewModel.add("First")
        viewModel.add("Second")
        val notes = viewModel.notes.first { it.isNotEmpty() }
        assertEquals(listOf("Second", "First"), notes.map(Note::text))
    }
}
