package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SettingsStore
import com.example.notes.data.SortOrder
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
    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), SettingsStore(FakeDataStore())) }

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
        val oldest = notes.last()

        viewModel.delete(oldest)

        assertEquals(listOf("same", "other"), texts())
        assertFalse(oldest in notes)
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
        assertEquals(listOf(true, true, false, false, false), notes.map { it.pinned })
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

    @Test
    fun `the order is the newest first, until it is switched`() = runNotesTest {
        assertEquals(SortOrder.NEWEST, sortOrder)

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, sortOrder)

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, sortOrder)
    }

    @Test
    fun `switching the order sorts the notes, and switching again restores them`() = runNotesTest {
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }

        viewModel.switchSortOrder()
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.switchSortOrder()
        assertEquals(listOf("apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `a note added or pinned takes its place in the alphabetical order`() = runNotesTest {
        viewModel.switchSortOrder()
        listOf("d", "a", "c").forEach { viewModel.add(it) }

        viewModel.add("B")
        assertEquals(listOf("a", "B", "c", "d"), texts())

        viewModel.setPinned(note("d"), true)
        viewModel.setPinned(note("B"), true)
        assertEquals(listOf("B", "d", "a", "c"), texts())
    }

    private val notes get() = viewModel.state.value!!.notes

    private val sortOrder get() = viewModel.state.value!!.sortOrder

    private fun note(text: String) = notes.single { it.text == text }

    private fun texts() = notes.map { it.text }

    /** Runs [body] while the state is collected, as it is by the screen. */
    private fun runNotesTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        body()
    }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        transform(data.value).also { data.value = it }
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
