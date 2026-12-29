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

/** The rules of the notes, without Android nor a database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `there are no notes at first`() = test {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `a note is added without its leading and trailing spaces`() = test {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is ignored`() = test {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("   "))
        assertFalse(viewModel.add(" \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note comes first`() = test {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `only the deleted note is removed, even among identical ones`() = test {
        listOf("same", "other", "same").forEach(viewModel::add)
        val oldest = viewModel.notes.value.last()
        viewModel.delete(oldest)
        assertEquals(listOf("same", "other"), texts())
    }

    @Test
    fun `a new note is not pinned`() = test {
        viewModel.add("one")
        assertFalse(viewModel.notes.value.single().pinned)
    }

    @Test
    fun `the pinned notes come first, the newest first in each group`() = test {
        listOf("one", "two", "three", "four").forEach(viewModel::add)
        toggle("three")
        toggle("one")
        assertEquals(listOf("three", "one", "four", "two"), texts())

        viewModel.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() = test {
        listOf("one", "two", "three").forEach(viewModel::add)
        toggle("two")
        toggle("two")
        assertEquals(listOf("three", "two", "one"), texts())
        assertTrue(viewModel.notes.value.none { it.pinned })
    }

    private fun toggle(text: String) = viewModel.togglePinned(viewModel.notes.value.single { it.text == text })

    private fun texts() = viewModel.notes.value.map { it.text }

    private fun test(body: TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch { viewModel.notes.collect {} }
        body()
    }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> = notes.map { all -> all.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id)) }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun deleteById(id: Long) = notes.update { all -> all.filterNot { it.id == id } }
}
