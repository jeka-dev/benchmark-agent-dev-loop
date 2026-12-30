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

/** The rules of the application, on a DAO in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val viewModel by lazy { NotesViewModel(FakeNoteDao()) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `there is no note at first`() = test {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without its leading and trailing spaces`() = test {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `refuses a blank text`() = test {
        for (text in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(text))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = test {
        for (text in listOf("b", "c", "a")) viewModel.add(text)
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() = test {
        for (text in listOf("same", "other", "same")) viewModel.add(text)
        viewModel.delete(viewModel.notes.value!!.first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = test {
        for (text in listOf("a", "b", "c", "d")) viewModel.add(text)
        setPinned("c", true)
        setPinned("a", true)
        assertEquals(listOf("c", "a", "d", "b"), texts())

        viewModel.add("e")
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())
    }

    @Test
    fun `puts an unpinned note back at its place`() = test {
        for (text in listOf("a", "b", "c")) viewModel.add(text)
        setPinned("b", true)
        assertEquals(listOf("b", "c", "a"), texts())
        setPinned("b", false)
        assertEquals(listOf("c", "b", "a"), texts())
    }

    private fun setPinned(text: String, pinned: Boolean) =
        viewModel.setPinned(viewModel.notes.value!!.single { it.text == text }, pinned)

    private fun texts() = viewModel.notes.value?.map { it.text }

    private fun test(body: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.notes.collect {} }
        body()
    }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observePinnedThenNewestFirst(): Flow<List<Note>> =
        notes.map { list -> list.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id }) }

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { list -> list.filter { it.id != id } }
}
