package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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

/** The rules on the text of a note, in plain Kotlin. */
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
    fun `a note is stored without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun `a blank text is refused`() = runTest {
        for (blank in listOf("", " ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun `deleting removes only the given note, even among identical texts`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.observeNewestFirst().first()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), dao.observeNewestFirst().first())
    }

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeNewestFirst(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) =
            notes.update { listOf(note.copy(id = ++lastId)) + it }

        override suspend fun deleteById(id: Long) =
            notes.update { all -> all.filterNot { it.id == id } }

        suspend fun texts() = observeNewestFirst().first().map { it.text }
    }
}
