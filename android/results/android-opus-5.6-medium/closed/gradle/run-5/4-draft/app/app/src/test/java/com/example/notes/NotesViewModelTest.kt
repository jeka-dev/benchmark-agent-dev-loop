package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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

/** The rules of the application, in plain Kotlin. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, SortOrderStore(FakePreferences()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a note is stored without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun `a blank text is refused`() = runTest {
        for (blank in listOf("", " ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun `deleting removes only the given note, even among identical texts`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = dao.observeAll().first()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), dao.observeAll().first())
    }

    @Test
    fun `toggling pins only the given note, then unpins it`() = runTest {
        repeat(2) { viewModel.add("Same") }
        fun pinnedIds() = dao.notes.value.filter { it.pinned }.map { it.id }

        viewModel.togglePinned(dao.notes.value.single { it.id == 1L })
        assertEquals(listOf(1L), pinnedIds())
        viewModel.togglePinned(dao.notes.value.single { it.id == 1L })
        assertEquals(emptyList<Long>(), pinnedIds())
    }

    @Test
    fun `toggling the order sorts the notes, new ones included, and back`() = runTest {
        suspend fun state() = viewModel.state.filterNotNull().first().let { it.sortOrder to it.notes.map(Note::text) }
        viewModel.add("banana")
        viewModel.add("Cherry")
        assertEquals(SortOrder.NEWEST to listOf("Cherry", "banana"), state())
        viewModel.toggleSortOrder()
        viewModel.add("Apple")
        assertEquals(SortOrder.A_TO_Z to listOf("Apple", "banana", "Cherry"), state())
        viewModel.toggleSortOrder()
        assertEquals(SortOrder.NEWEST to listOf("Apple", "Cherry", "banana"), state())
    }

    private class FakePreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) =
            notes.update { listOf(note.copy(id = ++lastId)) + it }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun deleteById(id: Long) =
            notes.update { all -> all.filterNot { it.id == id } }

        suspend fun texts() = observeAll().first().map { it.text }
    }
}
