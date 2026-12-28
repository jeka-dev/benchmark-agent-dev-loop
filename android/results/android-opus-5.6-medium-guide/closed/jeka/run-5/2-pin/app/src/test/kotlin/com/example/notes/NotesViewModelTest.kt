package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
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

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = NotesViewModel(dao)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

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

    private fun notes() = runBlocking { dao.pinnedThenNewestFirst().first() }

    private fun texts() = notes().map { it.text }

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
