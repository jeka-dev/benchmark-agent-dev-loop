package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Rules of adding and deleting, without Android nor database. */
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
    fun addTrimsTheText() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun addIgnoresBlankText() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \t\n "))
        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun deleteRemovesOnlyTheGivenNoteAmongIdenticalOnes() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (first, second) = dao.stored.value

        viewModel.delete(first)

        assertEquals(listOf(second), dao.stored.value)
    }

    @Test
    fun togglePinPinsThenUnpinsOnlyTheGivenNote() {
        viewModel.add("Same")
        viewModel.add("Same")

        viewModel.togglePin(dao.stored.value[0])
        assertEquals(listOf(true, false), dao.stored.value.map { it.pinned })

        viewModel.togglePin(dao.stored.value[0])
        assertEquals(listOf(false, false), dao.stored.value.map { it.pinned })
    }

    private class FakeNoteDao : NoteDao {
        val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        fun texts() = stored.value.map { it.text }

        override fun observePinnedThenNewestFirst(): Flow<List<Note>> = stored.map { notes ->
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
        }

        override suspend fun insert(note: Note) {
            stored.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            stored.value = stored.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun deleteById(id: Long) {
            stored.value = stored.value.filter { it.id != id }
        }
    }
}
