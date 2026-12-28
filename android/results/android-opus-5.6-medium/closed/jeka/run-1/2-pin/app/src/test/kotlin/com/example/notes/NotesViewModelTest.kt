package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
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

/** The rules of the notes, on the plain JVM with an in-memory DAO. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun notes() = viewModel.notes.filterNotNull().first()

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `there is no note at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds a note without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `adds nothing when the text is blank`() = runTest {
        listOf("", "   ", " \n\t ").forEach { assertFalse(viewModel.add(it)) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest note first`() = runTest {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even among notes of the same text`() = runTest {
        listOf("same", "other", "same").forEach(viewModel::add)
        val (newest, other, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(other, oldest), notes())
    }

    @Test
    fun `pins only the given note, then unpins it`() = runTest {
        listOf("same", "same").forEach(viewModel::add)
        val oldest = notes().last()
        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.id), notes().filter { it.pinned }.map { it.id })

        viewModel.togglePin(notes().single { it.pinned })
        assertTrue(notes().none { it.pinned })
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        viewModel.add("one")
        assertFalse(notes().single().pinned)
    }
}

/** Keeps the newest first. The order of the pinned notes is the one of the query: see NotesDatabaseTest. */
private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeNotes(): Flow<List<Note>> = notes

    override suspend fun insert(note: Note) = notes.update { listOf(note.copy(id = ++lastId)) + it }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun deleteById(id: Long) = notes.update { list -> list.filter { it.id != id } }
}
