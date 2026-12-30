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

/** The rules of the notes, in plain Kotlin: no Android class, no database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private val viewModel by lazy { NotesViewModel(dao) }

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() = assertNotes()

    @Test
    fun `adds the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        assertNotes("Buy  milk")
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertNotes()
    }

    @Test
    fun `lists the newest first`() {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertNotes("three", "two", "one")
    }

    @Test
    fun `deletes only the given note, even among identical texts`() {
        listOf("same", "other", "same").forEach(viewModel::add)
        viewModel.delete(notes().first())
        assertNotes("other", "same")
    }

    private fun assertNotes(vararg expected: String) =
        assertEquals(expected.toList(), notes().map { it.text })

    private fun notes(): List<Note> = runBlocking {
        val expected = dao.observeNewestFirst().first()
        viewModel.notes.first { it == expected }
    }
}

private class FakeNoteDao : NoteDao {
    private val stored = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeNewestFirst(): Flow<List<Note>> = stored.map { it.sortedByDescending(Note::id) }

    override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

    override suspend fun delete(id: Long) = stored.update { notes -> notes.filter { it.id != id } }
}
