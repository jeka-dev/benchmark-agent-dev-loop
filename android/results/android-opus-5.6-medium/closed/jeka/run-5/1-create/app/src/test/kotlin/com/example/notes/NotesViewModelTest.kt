package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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

    private val viewModel by lazy { NotesViewModel(InMemoryNoteDao()) }

    @Before
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() = withNotes { assertEquals(emptyList<String>(), texts()) }

    @Test
    fun `adds a note without its leading and trailing spaces`() = withNotes {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() = withNotes {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest note first`() = withNotes {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even among notes with the same text`() = withNotes {
        listOf("same", "other", "same").forEach(viewModel::add)
        viewModel.delete(viewModel.notes.value.first())
        assertEquals(listOf("other", "same"), texts())
    }

    private fun texts() = viewModel.notes.value.map { it.text }

    /** Runs the test while the notes are observed, as they are by the screen. */
    private fun withNotes(test: TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.notes.collect {} }
        test()
    }

    private class InMemoryNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun newestFirst() = notes

        override suspend fun insert(note: Note) {
            notes.value = listOf(note.copy(id = ++lastId)) + notes.value
        }

        override suspend fun delete(note: Note) {
            notes.value = notes.value.filter { it.id != note.id }
        }
    }
}
