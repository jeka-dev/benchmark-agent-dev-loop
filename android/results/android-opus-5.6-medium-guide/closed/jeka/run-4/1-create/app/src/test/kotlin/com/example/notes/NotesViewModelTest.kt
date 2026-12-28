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

/** The rules of the notes, without any Android class. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = InMemoryNoteDao()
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
    fun `adds a note without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        listOf("same", "other", "same").forEach(viewModel::add)
        viewModel.delete(notes().first())
        assertEquals(listOf("other", "same"), texts())
    }

    private fun notes() = runBlocking { dao.newestFirst().first() }.also { stored ->
        // What the screen gets is what is stored.
        assertEquals(stored, runBlocking { viewModel.notes.first { it == stored } })
    }

    private fun texts() = notes().map { it.text }
}

private class InMemoryNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun newestFirst(): Flow<List<Note>> = notes.map { all -> all.sortedByDescending { it.id } }

    override suspend fun insert(note: Note) {
        notes.value += note.copy(id = ++lastId)
    }

    override suspend fun delete(id: Long) {
        notes.value = notes.value.filter { it.id != id }
    }
}
