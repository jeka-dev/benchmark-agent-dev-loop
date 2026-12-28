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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules of the notes, on the plain JVM. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, Settings(FakeDataStore()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the notes are not loaded until they are observed, then empty`() = runTest {
        assertNull(viewModel.state.value)
        observeNotes()
        assertEquals(NotesState(emptyList(), SortOrder.NEWEST), viewModel.state.value)
    }

    @Test
    fun `a note is added without its leading and trailing spaces`() = runTest {
        observeNotes()
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is not added`() = runTest {
        observeNotes()
        for (blank in listOf("", " ", " \n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note is first`() = runTest {
        observeNotes()
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deleting a note keeps the others, even with the same text`() = runTest {
        observeNotes()
        listOf("same", "other", "same").forEach(viewModel::add)
        val newest = notes.first()
        viewModel.delete(newest)
        assertEquals(listOf("other", "same"), texts())
        assertFalse(newest in notes)
    }

    @Test
    fun `an added note is not pinned`() = runTest {
        observeNotes()
        viewModel.add("one")
        assertFalse(notes.single().pinned)
    }

    @Test
    fun `pinning a note, then unpinning it, moves only that note`() = runTest {
        observeNotes()
        listOf("same", "other", "same").forEach(viewModel::add)
        val oldest = notes.last()

        viewModel.togglePin(oldest)
        assertEquals(listOf(1L, 3L, 2L), notes.map { it.id })
        assertEquals(listOf(true, false, false), notes.map { it.pinned })

        viewModel.togglePin(notes.first())
        assertEquals(listOf(3L, 2L, 1L), notes.map { it.id })
        assertTrue(notes.none { it.pinned })
    }

    @Test
    fun `each switch changes the order of the notes`() = runTest {
        observeNotes()
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, viewModel.state.value!!.sortOrder)

        viewModel.switchSortOrder()
        assertEquals(SortOrder.A_TO_Z, viewModel.state.value!!.sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.add("Blueberry")
        viewModel.togglePin(notes.first { it.text == "Cherry" })
        assertEquals(listOf("Cherry", "apple", "banana", "Blueberry"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, viewModel.state.value!!.sortOrder)
        assertEquals(listOf("Cherry", "Blueberry", "apple", "banana"), texts())
    }

    private fun TestScope.observeNotes() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
    }

    private val notes get() = viewModel.state.value!!.notes

    private fun texts() = notes.map { it.text }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> = notes

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { list -> list.filterNot { it.id == id } }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}
