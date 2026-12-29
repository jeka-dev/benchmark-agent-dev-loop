package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `there is no note at first`() = runNotesTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `a note is added without its leading and trailing spaces`() = runNotesTest {
        assertTrue(viewModel.add("  Buy  milk "))

        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is not added`() = runNotesTest {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("   "))
        assertFalse(viewModel.add(" \n\t"))

        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note is the first`() = runNotesTest {
        viewModel.add("one")
        viewModel.add("two")
        viewModel.add("three")

        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `only the deleted note is removed, even when another has the same text`() = runNotesTest {
        viewModel.add("same")
        viewModel.add("other")
        viewModel.add("same")
        val oldest = viewModel.notes.value.last()

        viewModel.delete(oldest)

        assertEquals(listOf("same", "other"), texts())
        assertFalse(oldest in viewModel.notes.value)
    }

    @Test
    fun `a note is not pinned when it is added`() = runNotesTest {
        viewModel.add("one")

        assertFalse(note("one").pinned)
    }

    @Test
    fun `the pinned notes come first, the newest first in each group`() = runNotesTest {
        listOf("one", "two", "three", "four", "five").forEach { viewModel.add(it) }

        // The order in which the notes are pinned does not matter.
        viewModel.setPinned(note("four"), true)
        viewModel.setPinned(note("two"), true)

        assertEquals(listOf("four", "two", "five", "three", "one"), texts())
        assertEquals(listOf(true, true, false, false, false), viewModel.notes.value.map { it.pinned })
    }

    @Test
    fun `a new note comes after the pinned notes`() = runNotesTest {
        viewModel.add("one")
        viewModel.add("two")
        viewModel.setPinned(note("one"), true)

        viewModel.add("three")

        assertEquals(listOf("one", "three", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() = runNotesTest {
        listOf("one", "two", "three").forEach { viewModel.add(it) }
        viewModel.setPinned(note("two"), true)
        assertEquals(listOf("two", "three", "one"), texts())

        viewModel.setPinned(note("two"), false)

        assertEquals(listOf("three", "two", "one"), texts())
        assertFalse(note("two").pinned)
    }

    @Test
    fun `a pinned note can be deleted`() = runNotesTest {
        viewModel.add("one")
        viewModel.add("two")
        viewModel.setPinned(note("one"), true)

        viewModel.delete(note("one"))

        assertEquals(listOf("two"), texts())
    }

    private fun note(text: String) = viewModel.notes.value.single { it.text == text }

    private fun texts() = viewModel.notes.value.map { it.text }

    /** Runs [body] while the notes are collected, as they are by the screen. */
    private fun runNotesTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch { viewModel.notes.collect {} }
        body()
    }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll() = notes

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
}
