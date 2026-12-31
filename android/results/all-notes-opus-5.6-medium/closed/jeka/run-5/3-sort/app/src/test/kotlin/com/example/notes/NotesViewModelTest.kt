package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules of the view model alone, on a DAO in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, SortOrderStore(FakeDataStore()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun texts() = dao.notes.value.map { it.text }

    @Test
    fun `add trims the text and keeps inner spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `add refuses a blank text`() {
        for (blank in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(blank))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `delete removes only the given note, even among identical texts`() {
        repeat(2) { viewModel.add("Same") }
        val (first, second) = dao.notes.value
        viewModel.delete(first)
        assertEquals(listOf(second), dao.notes.value)
    }

    @Test
    fun `shows the newest first by default`() {
        viewModel.add("One")
        viewModel.add("Two")
        assertShows(SortOrder.NEWEST, "Two", "One")
    }

    /** Waits for the state: it is computed on another thread. */
    private fun assertShows(sortOrder: SortOrder, vararg texts: String) = runBlocking {
        val expected = sortOrder to texts.toList()
        val shown = viewModel.state.map { state -> state.sortOrder to state.notes.map { it.text } }
        val last = withTimeoutOrNull(5_000) { shown.first { it == expected } } ?: shown.first()
        assertEquals(expected, last)
    }

    @Test
    fun `toggleSortOrder switches between newest and alphabetical`() {
        for (text in listOf("banana", "Cherry", "apple")) viewModel.add(text)
        assertShows(SortOrder.NEWEST, "apple", "Cherry", "banana")
        viewModel.toggleSortOrder()
        assertShows(SortOrder.ALPHABETICAL, "apple", "banana", "Cherry")
        viewModel.toggleSortOrder()
        assertShows(SortOrder.NEWEST, "apple", "Cherry", "banana")
    }

    @Test
    fun `a note added or pinned takes its place in the alphabetical order`() {
        viewModel.toggleSortOrder()
        for (text in listOf("banana", "Cherry", "apple")) viewModel.add(text)
        assertShows(SortOrder.ALPHABETICAL, "apple", "banana", "Cherry")
        viewModel.togglePin(dao.notes.value.single { it.text == "Cherry" })
        assertShows(SortOrder.ALPHABETICAL, "Cherry", "apple", "banana")
    }

    @Test
    fun `a new note is not pinned`() {
        viewModel.add("One")
        assertFalse(dao.notes.value.single().pinned)
    }

    @Test
    fun `togglePin pins then unpins only the given note, even among identical texts`() {
        repeat(2) { viewModel.add("Same") }
        viewModel.togglePin(dao.notes.value[0])
        assertEquals(listOf(true, false), dao.notes.value.map { it.pinned })
        viewModel.togglePin(dao.notes.value[0])
        assertEquals(listOf(false, false), dao.notes.value.map { it.pinned })
    }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

private class FakeNoteDao : NoteDao {
    val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> = notes

    override suspend fun insert(note: Note) {
        notes.value += note.copy(id = ++lastId)
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
    }

    override suspend fun deleteById(id: Long) {
        notes.value = notes.value.filter { it.id != id }
    }
}
