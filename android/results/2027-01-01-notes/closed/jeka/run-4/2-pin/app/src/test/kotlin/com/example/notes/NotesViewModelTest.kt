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

/** The rules on the notes, without any Android class. */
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
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even if another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `pins then unpins only the given note, even if another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        assertFalse(newest.pinned || oldest.pinned)

        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())

        viewModel.togglePin(oldest.copy(pinned = true))
        assertEquals(listOf(newest, oldest), notes())
    }

    private fun notes() = runBlocking { dao.pinnedThenNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun pinnedThenNewestFirst(): Flow<List<Note>> =
        notes.map { all -> all.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { all -> all.filterNot { it.id == id } }
}
