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

/** The rules of the application, in plain JUnit, over a DAO kept in memory. */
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

    private suspend fun notes() = viewModel.notes.first { it != null }!!

    @Test
    fun startsEmpty() = runTest {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun addTrimsTheText() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), notes().map { it.text })
    }

    @Test
    fun addIgnoresBlankText() = runTest {
        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun deleteRemovesOnlyThatNoteEvenAmongDuplicates() = runTest {
        repeat(3) { viewModel.add("Same") }
        val before = notes()
        viewModel.delete(before[1])
        assertEquals(listOf(before[0], before[2]), dao.observeOrdered().first())
    }

    @Test
    fun togglePinPinsThenUnpinsOnlyThatNote() = runTest {
        repeat(3) { viewModel.add("Same") }
        val target = notes()[1]
        assertFalse(target.pinned)

        viewModel.togglePin(target)
        val pinned = dao.observeOrdered().first()
        assertEquals(listOf(target.copy(pinned = true)), pinned.filter { it.pinned })

        viewModel.togglePin(pinned.single { it.pinned })
        assertTrue(dao.observeOrdered().first().none { it.pinned })
    }

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeOrdered() = stored.map { notes ->
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
        }

        override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) = stored.update { notes ->
            notes.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(id: Long) = stored.update { notes -> notes.filter { it.id != id } }
    }
}
