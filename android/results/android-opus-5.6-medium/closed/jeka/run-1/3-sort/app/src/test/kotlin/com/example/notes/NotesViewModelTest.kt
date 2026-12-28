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
import kotlinx.coroutines.flow.updateAndGet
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

/** The rules of the notes, on the plain JVM with in-memory stores. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), SortOrderStore(FakeDataStore())) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun state() = viewModel.state.filterNotNull().first()

    private suspend fun notes() = state().notes

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `there is no note at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds a note without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `adds nothing when the text is blank`() = runTest {
        listOf("", "   ", " \n\t ").forEach { assertFalse(viewModel.add(it)) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest note first`() = runTest {
        listOf("one", "two", "three").forEach(viewModel::add)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note, even among notes of the same text`() = runTest {
        listOf("same", "other", "same").forEach(viewModel::add)
        val (newest, other, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(other, oldest), notes())
    }

    @Test
    fun `pins only the given note, then unpins it`() = runTest {
        listOf("same", "same").forEach(viewModel::add)
        val oldest = notes().last()
        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.id), notes().filter { it.pinned }.map { it.id })

        viewModel.togglePin(notes().single { it.pinned })
        assertTrue(notes().none { it.pinned })
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        viewModel.add("one")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `switches between the newest first and the alphabetical order`() = runTest {
        listOf("banana", "Cherry", "apple").forEach(viewModel::add)
        assertEquals(SortOrder.NEWEST, state().sortOrder)

        viewModel.switchSortOrder()
        assertEquals(SortOrder.A_TO_Z, state().sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `lists the pinned notes first, in the chosen order`() = runTest {
        listOf("Banana", "apple", "date", "Cherry").forEach(viewModel::add)
        notes().filter { it.text == "Banana" || it.text == "date" }.forEach(viewModel::togglePin)
        assertEquals(listOf("date", "Banana", "Cherry", "apple"), texts())

        viewModel.switchSortOrder()
        assertEquals(listOf("Banana", "date", "apple", "Cherry"), texts())
    }

    @Test
    fun `puts a new note at its alphabetical place`() = runTest {
        viewModel.switchSortOrder()
        listOf("a", "c", "B").forEach(viewModel::add)
        assertEquals(listOf("a", "B", "c"), texts())
    }
}

/** Orders the notes as the query, itself covered by NotesDatabaseTest. */
private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeNotes(): Flow<List<Note>> =
        notes.map { list -> list.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id }) }

    override suspend fun insert(note: Note) = notes.update { listOf(note.copy(id = ++lastId)) + it }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun deleteById(id: Long) = notes.update { list -> list.filter { it.id != id } }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
        data.updateAndGet { transform(it) }
}
