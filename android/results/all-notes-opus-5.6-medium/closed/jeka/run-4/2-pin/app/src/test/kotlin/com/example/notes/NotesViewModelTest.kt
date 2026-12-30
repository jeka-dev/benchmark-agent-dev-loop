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

/** The rules, without Android nor database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `trims the added text`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `refuses a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even if another has the same text`() {
        viewModel.add("same")
        viewModel.add("other")
        viewModel.add("same")
        viewModel.delete(notes().first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `adds notes that are not pinned`() {
        viewModel.add("Buy milk")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `pins and unpins only the given note, even if another has the same text`() {
        viewModel.add("same")
        viewModel.add("same")
        val (newest, oldest) = notes()

        viewModel.setPinned(oldest, true)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())

        viewModel.setPinned(oldest, false)
        assertEquals(listOf(newest, oldest), notes())
    }

    private fun notes(): List<Note> = runBlocking { viewModel.notes.first { it != null }!! }

    private fun texts() = notes().map { it.text }

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> =
            notes.map { list -> list.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

        override suspend fun insert(note: Note) {
            notes.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(note: Note) {
            notes.value = notes.value.filter { it.id != note.id }
        }
    }
}
