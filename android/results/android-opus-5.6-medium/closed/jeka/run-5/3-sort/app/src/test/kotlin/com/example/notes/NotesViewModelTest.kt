package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val viewModel by lazy { NotesViewModel(InMemoryNoteDao(), SortOrderStore(InMemoryPreferences())) }

    @Before
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() = withNotes { assertEquals(emptyList<String>(), texts()) }

    @Test
    fun `adds a note without its leading and trailing spaces`() = withNotes {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() = withNotes {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest note first`() = withNotes {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even among notes with the same text`() = withNotes {
        listOf("same", "other", "same").forEach(viewModel::add)
        viewModel.delete(viewModel.state.value.notes.first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = withNotes {
        listOf("one", "two", "three", "four").forEach(viewModel::add)
        togglePinned("three")
        togglePinned("one")
        assertEquals(listOf("three", "one", "four", "two"), texts())
        assertEquals(listOf(true, true, false, false), viewModel.state.value.notes.map { it.pinned })

        viewModel.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `puts an unpinned note back in its place`() = withNotes {
        listOf("one", "two", "three").forEach(viewModel::add)
        togglePinned("two")
        togglePinned("two")
        assertEquals(listOf("three", "two", "one"), texts())
        assertTrue(viewModel.state.value.notes.none { it.pinned })
    }

    @Test
    fun `switches between the newest first and the alphabetical order`() = withNotes {
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, viewModel.state.value.order)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.toggleOrder()
        assertEquals(SortOrder.ALPHABETICAL, viewModel.state.value.order)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.toggleOrder()
        assertEquals(SortOrder.NEWEST, viewModel.state.value.order)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `keeps the alphabetical order when notes are added and pinned`() = withNotes {
        viewModel.toggleOrder()
        listOf("banana", "Cherry", "apple", "Date").forEach(viewModel::add)
        togglePinned("Date")
        togglePinned("banana")
        assertEquals(listOf("banana", "Date", "apple", "Cherry"), texts())
    }

    private fun togglePinned(text: String) = viewModel.togglePinned(viewModel.state.value.notes.single { it.text == text })

    private fun texts() = viewModel.state.value.notes.map { it.text }

    /** Runs the test while the notes are observed, as they are by the screen. */
    private fun withNotes(test: TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        test()
    }

    private class InMemoryNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun all() = notes

        override suspend fun insert(note: Note) = update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(note: Note) = update { all -> all.filter { it.id != note.id } }

        private fun update(change: (List<Note>) -> List<Note>) {
            notes.value = change(notes.value)
        }
    }

    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }
}
