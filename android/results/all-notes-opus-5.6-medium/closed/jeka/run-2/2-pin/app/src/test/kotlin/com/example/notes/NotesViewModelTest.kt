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
import org.junit.Before
import org.junit.Test

/** The rules of the application, in plain JVM code: the DAO is a fake. */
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
    fun `is empty at first start`() {
        assertEquals("", viewModel.draft)
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        assertEquals(listOf("Buy milk"), texts())
        assertEquals("", viewModel.draft)
    }

    @Test
    fun `keeps the spaces inside the text`() {
        add(" Buy  oat milk ")
        assertEquals(listOf("Buy  oat milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        for (blank in listOf("", "   ", "\n\t ")) {
            add(blank)
            assertEquals(blank, viewModel.draft)
        }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `exposes the newest note first`() {
        add("first")
        add("second")
        assertEquals(listOf("second", "first"), texts())
    }

    @Test
    fun `deletes only the given note, even among identical texts`() {
        add("same")
        add("same")
        add("other")
        val oldest = notes().last()
        viewModel.deleteNote(oldest)
        assertEquals(listOf("other", "same"), texts())
        assertEquals(false, oldest in notes())
    }

    @Test
    fun `a new note is not pinned`() {
        add("a")
        assertEquals(false, notes().single().pinned)
    }

    @Test
    fun `pinned notes come first, the newest first in each group`() {
        listOf("a", "b", "c", "d").forEach(::add)
        toggle("c")
        toggle("a") // the order is the one of creation, not of pinning
        assertEquals(listOf("c", "a", "d", "b"), texts())
        add("e")
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() {
        listOf("a", "b", "c").forEach(::add)
        toggle("b")
        assertEquals(listOf("b", "c", "a"), texts())
        toggle("b")
        assertEquals(listOf("c", "b", "a"), texts())
        assertEquals(true, notes().none { it.pinned })
    }

    private fun toggle(text: String) = viewModel.togglePinned(notes().single { it.text == text })

    private fun add(text: String) {
        viewModel.onDraftChange(text)
        viewModel.addNote()
    }

    private fun notes(): List<Note> = runBlocking {
        val expected = dao.observePinnedThenNewestFirst().first()
        viewModel.notes.first { it == expected }
    }

    private fun texts() = notes().map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val rows = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observePinnedThenNewestFirst(): Flow<List<Note>> =
        rows.map { notes -> notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id }) }

    override suspend fun insert(note: Note) = rows.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        rows.update { notes -> notes.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun deleteById(id: Long) = rows.update { notes -> notes.filter { it.id != id } }
}
