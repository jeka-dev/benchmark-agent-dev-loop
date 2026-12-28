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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules of the notes, on the plain JVM. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts empty`() = notesTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without its leading and trailing spaces`() = notesTest {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() = notesTest {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = notesTest {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even among identical texts`() = notesTest {
        listOf("same", "other", "same").forEach(viewModel::add)
        val oldest = viewModel.notes.value.last()
        viewModel.delete(oldest)
        assertEquals(listOf("same", "other"), texts())
        assertFalse(oldest in viewModel.notes.value)
    }

    private fun texts() = viewModel.notes.value.map { it.text }

    private fun notesTest(body: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.notes.collect {} }
        body()
    }

    private class FakeNoteDao : NoteDao {
        private val rows = MutableStateFlow(emptyList<Note>())
        private var nextId = 1L

        override fun observeNewestFirst(): Flow<List<Note>> =
            rows.map { notes -> notes.sortedByDescending { it.id } }

        override suspend fun insert(note: Note) = rows.update { it + note.copy(id = nextId++) }

        override suspend fun delete(id: Long) = rows.update { notes -> notes.filter { it.id != id } }
    }
}
