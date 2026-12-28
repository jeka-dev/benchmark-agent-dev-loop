package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules of the notes, on the plain JVM. */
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
    fun `the notes are not loaded until they are observed, then empty`() = runTest {
        assertNull(viewModel.notes.value)
        observeNotes()
        assertEquals(emptyList<Note>(), viewModel.notes.value)
    }

    @Test
    fun `a note is added without its leading and trailing spaces`() = runTest {
        observeNotes()
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is not added`() = runTest {
        observeNotes()
        for (blank in listOf("", " ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note is first`() = runTest {
        observeNotes()
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deleting a note keeps the others, even with the same text`() = runTest {
        observeNotes()
        listOf("same", "other", "same").forEach(viewModel::add)
        val newest = viewModel.notes.value!!.first()
        viewModel.delete(newest)
        assertEquals(listOf("other", "same"), texts())
        assertFalse(newest in viewModel.notes.value!!)
    }

    private fun TestScope.observeNotes() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.notes.collect {} }
    }

    private fun texts() = viewModel.notes.value!!.map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeNewestFirst(): Flow<List<Note>> =
        notes.map { list -> list.sortedByDescending { it.id } }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun delete(id: Long) = notes.update { list -> list.filterNot { it.id == id } }
}
