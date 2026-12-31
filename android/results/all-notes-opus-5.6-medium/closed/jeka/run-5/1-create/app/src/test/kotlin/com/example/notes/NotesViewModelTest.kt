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

/** The rules of the view model alone, on a DAO in memory. */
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

    private fun texts() = dao.notes.value.map { it.text }

    @Test
    fun `add trims the text and keeps inner spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `add refuses a blank text`() {
        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `delete removes only the given note, even among identical texts`() {
        repeat(2) { viewModel.add("Same") }
        val (first, second) = dao.notes.value
        viewModel.delete(first)
        assertEquals(listOf(second), dao.notes.value)
    }

    @Test
    fun `notes exposes the newest first`() {
        viewModel.add("One")
        viewModel.add("Two")
        val notes = runBlocking { viewModel.notes.first { it.size == 2 } }
        assertEquals(listOf("Two", "One"), notes.map { it.text })
    }
}

private class FakeNoteDao : NoteDao {
    val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeNewestFirst(): Flow<List<Note>> = notes.map { it.sortedByDescending(Note::id) }

    override suspend fun insert(note: Note) {
        notes.value += note.copy(id = ++lastId)
    }

    override suspend fun deleteById(id: Long) {
        notes.value = notes.value.filter { it.id != id }
    }
}
