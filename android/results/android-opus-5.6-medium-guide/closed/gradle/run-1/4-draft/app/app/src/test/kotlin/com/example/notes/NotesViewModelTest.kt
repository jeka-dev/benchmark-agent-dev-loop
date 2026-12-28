package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

/** The rules of the notes, on a fake storage. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dao = FakeNoteDao()
    private val sortOrderStore = SortOrderStore(FakePreferences())

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `adds a note without its leading and trailing spaces`() {
        assertTrue(NotesViewModel(dao, sortOrderStore).add("  Buy  milk "))

        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        val viewModel = NotesViewModel(dao, sortOrderStore)

        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))

        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        val viewModel = NotesViewModel(dao, sortOrderStore)
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.notes.value

        viewModel.delete(newest)

        assertEquals(listOf(oldest), dao.notes.value)
    }

    @Test
    fun `pins the given note, then unpins it`() {
        val viewModel = NotesViewModel(dao, sortOrderStore)
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.notes.value

        viewModel.togglePinned(oldest)
        assertEquals(listOf(newest, oldest.copy(pinned = true)), dao.notes.value)

        viewModel.togglePinned(oldest.copy(pinned = true))
        assertEquals(listOf(newest, oldest), dao.notes.value)
    }

    @Test
    fun `exposes the stored notes`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotesViewModel(dao, sortOrderStore)
        backgroundScope.launch { viewModel.state.collect {} }
        assertEquals(NotesState(emptyList(), SortOrder.NEWEST), viewModel.state.value)

        viewModel.add("First")
        viewModel.add("Second")

        assertEquals(listOf("Second", "First"), viewModel.state.value?.notes?.map { it.text })
    }

    @Test
    fun `switches the order of the notes at each press`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotesViewModel(dao, sortOrderStore)
        backgroundScope.launch { viewModel.state.collect {} }
        for (text in listOf("b", "C", "a")) viewModel.add(text)
        fun shown() = viewModel.state.value?.let { it.sortOrder to it.notes.map(Note::text) }
        assertEquals(SortOrder.NEWEST to listOf("a", "C", "b"), shown())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL to listOf("a", "b", "C"), shown())

        viewModel.togglePinned(dao.notes.value.single { it.text == "C" })
        assertEquals(SortOrder.ALPHABETICAL to listOf("C", "a", "b"), shown())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST to listOf("C", "a", "b"), shown())
    }

    private class FakePreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        fun texts() = notes.value.map { it.text }

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) =
            notes.update { listOf(note.copy(id = ++lastId)) + it }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
