package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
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

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), SortOrderStore(FakeDataStore())) }

    @Before
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    private suspend fun state() = viewModel.state.filterNotNull().first()
    private suspend fun notes() = state().notes
    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `there is no note at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `a note is added without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is refused`() = runTest {
        for (blank in listOf("", "   ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `only the deleted note goes, even when another has the same text`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        viewModel.add("Buy milk")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `only the chosen note is pinned then unpinned, even when another has the same text`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = notes()
        viewModel.setPinned(oldest, true)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())
        viewModel.setPinned(oldest, false)
        assertEquals(listOf(newest, oldest), notes())
    }

    @Test
    fun `switching the order sorts the notes, and those added or pinned later`() = runTest {
        for (text in listOf("b", "C", "a")) viewModel.add(text)
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("a", "C", "b"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("a", "b", "C"), texts())

        viewModel.add("Bb")
        viewModel.setPinned(notes().single { it.text == "C" }, true)
        assertEquals(listOf("C", "a", "b", "Bb"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("C", "Bb", "a", "b"), texts())
    }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

private class FakeNoteDao : NoteDao {
    private val stored = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> =
        stored.map { notes -> notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id }) }

    override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        stored.update { notes -> notes.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = stored.update { notes -> notes.filter { it.id != id } }
}
