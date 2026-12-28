package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

/** The rules of the notes, on a fake storage. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dao = FakeNoteDao()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `adds a note without its leading and trailing spaces`() {
        assertTrue(NotesViewModel(dao).add("  Buy  milk "))

        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        val viewModel = NotesViewModel(dao)

        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))

        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        val viewModel = NotesViewModel(dao)
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.notes.value

        viewModel.delete(newest)

        assertEquals(listOf(oldest), dao.notes.value)
    }

    @Test
    fun `pins the given note, then unpins it`() {
        val viewModel = NotesViewModel(dao)
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.notes.value

        viewModel.togglePinned(oldest)
        assertEquals(listOf(newest, oldest.copy(pinned = true)), dao.notes.value)

        viewModel.togglePinned(oldest.copy(pinned = true))
        assertEquals(listOf(newest, oldest), dao.notes.value)
    }

    @Test
    fun `exposes the stored notes`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotesViewModel(dao)
        backgroundScope.launch { viewModel.notes.collect {} }
        assertEquals(emptyList<Note>(), viewModel.notes.value)

        viewModel.add("First")
        viewModel.add("Second")

        assertEquals(listOf("Second", "First"), viewModel.notes.value?.map { it.text })
    }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        fun texts() = notes.value.map { it.text }

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) =
            notes.update { listOf(note.copy(id = ++lastId)) + it }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
