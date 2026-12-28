package com.example.notes

import androidx.lifecycle.SavedStateHandle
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
import org.junit.Before
import org.junit.Test

/** The rules of the application, on a plain JVM with an in-memory DAO. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val savedState = SavedStateHandle()
    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), savedState) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts empty`() = rulesTest {
        assertEquals(emptyList<String>(), texts())
        assertEquals("", viewModel.draft)
    }

    @Test
    fun `adding stores the text and empties the field`() = rulesTest {
        add("Buy milk")
        assertEquals(listOf("Buy milk"), texts())
        assertEquals("", viewModel.draft)
    }

    @Test
    fun `adding removes only leading and trailing spaces`() = rulesTest {
        add("  Buy  milk   ")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `adding a blank text does nothing`() = rulesTest {
        for (blank in listOf("", "   ", " \n\t ")) {
            add(blank)
            assertEquals(emptyList<String>(), texts())
            assertEquals(blank, viewModel.draft)
        }
    }

    @Test
    fun `newest note comes first`() = rulesTest {
        add("one")
        add("two")
        add("three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deleting removes only that note, even among identical texts`() = rulesTest {
        add("same")
        add("other")
        add("same")
        val oldest = viewModel.notes.value.last()
        viewModel.deleteNote(oldest)
        assertEquals(listOf("same", "other"), texts())
    }

    @Test
    fun `a new note is not pinned and goes below the pinned ones`() = rulesTest {
        add("one")
        viewModel.togglePinned(note("one"))
        add("two")
        assertEquals(listOf("one", "two"), texts())
        assertEquals(listOf(true, false), viewModel.notes.value.map { it.pinned })
    }

    @Test
    fun `pinned notes come first, the newest first in each group`() = rulesTest {
        listOf("one", "two", "three", "four").forEach(::add)
        // The order of pinning does not matter, only the age of the notes.
        viewModel.togglePinned(note("three"))
        viewModel.togglePinned(note("one"))
        assertEquals(listOf("three", "one", "four", "two"), texts())
    }

    @Test
    fun `unpinning puts the note back at its place`() = rulesTest {
        listOf("one", "two", "three").forEach(::add)
        viewModel.togglePinned(note("two"))
        assertEquals(listOf("two", "three", "one"), texts())
        viewModel.togglePinned(note("two"))
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `draft survives recreation of the view model`() = rulesTest {
        viewModel.onDraftChange("half writ")
        assertEquals("half writ", NotesViewModel(FakeNoteDao(), savedState).draft)
    }

    private fun rulesTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch { viewModel.notes.collect {} }
        body()
    }

    private fun add(text: String) {
        viewModel.onDraftChange(text)
        viewModel.addNote()
    }

    private fun note(text: String) = viewModel.notes.value.single { it.text == text }

    private fun texts() = viewModel.notes.value.map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val rows = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observePinnedThenNewest(): Flow<List<Note>> =
        rows.map { notes -> notes.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

    override suspend fun insert(note: Note) = rows.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        rows.update { notes -> notes.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun deleteById(id: Long) = rows.update { notes -> notes.filter { it.id != id } }
}
