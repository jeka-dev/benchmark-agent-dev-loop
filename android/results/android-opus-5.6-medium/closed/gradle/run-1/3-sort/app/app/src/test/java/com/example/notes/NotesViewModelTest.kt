package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SettingsRepository
import com.example.notes.data.SortOrder
import com.example.notes.ui.NotesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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
    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = NotesViewModel(dao, SettingsRepository(FakeDataStore()), TestScope(dispatcher))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun notes(): List<Note> = viewModel.uiState.first { it != null }!!.notes

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `there are no notes at first`() = runTest(dispatcher) {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adding trims the text`() = runTest(dispatcher) {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `adding a blank text does nothing`() = runTest(dispatcher) {
        for (blank in listOf("", "   ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deleting removes only that note, even among identical ones`() = runTest(dispatcher) {
        repeat(3) { viewModel.add("Same") }
        val before = notes()
        viewModel.delete(before[1])
        assertEquals(listOf(before[0], before[2]), dao.observeAll().first().sortedByDescending { it.id })
    }

    @Test
    fun `a new note is not pinned`() = runTest(dispatcher) {
        viewModel.add("Buy milk")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `toggling pins then unpins only that note`() = runTest(dispatcher) {
        repeat(3) { viewModel.add("Same") }
        val middle = notes()[1]
        viewModel.togglePinned(middle)
        val pinned = dao.observeAll().first().single { it.pinned }
        assertEquals(middle.id, pinned.id)
        viewModel.togglePinned(pinned)
        assertTrue(dao.observeAll().first().none { it.pinned })
    }

    @Test
    fun `switching the order sorts the notes, then switching again restores it`() = runTest(dispatcher) {
        for (text in listOf("b", "C", "a")) viewModel.add(text)
        assertEquals(SortOrder.NEWEST, viewModel.uiState.first { it != null }!!.sortOrder)
        assertEquals(listOf("a", "C", "b"), texts())

        viewModel.switchSortOrder()
        val sorted = viewModel.uiState.first { it?.sortOrder == SortOrder.ALPHABETICAL }!!
        assertEquals(listOf("a", "b", "C"), sorted.notes.map { it.text })

        viewModel.switchSortOrder()
        val restored = viewModel.uiState.first { it?.sortOrder == SortOrder.NEWEST }!!
        assertEquals(listOf("a", "C", "b"), restored.notes.map { it.text })
    }

    private class FakeDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var nextId = 1L

        override fun observeAll() = stored

        override suspend fun insert(note: Note) {
            stored.update { it + note.copy(id = nextId++) }
        }

        override suspend fun deleteById(id: Long) {
            stored.update { notes -> notes.filterNot { it.id == id } }
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            stored.update { notes -> notes.map { if (it.id == id) it.copy(pinned = pinned) else it } }
        }
    }
}
