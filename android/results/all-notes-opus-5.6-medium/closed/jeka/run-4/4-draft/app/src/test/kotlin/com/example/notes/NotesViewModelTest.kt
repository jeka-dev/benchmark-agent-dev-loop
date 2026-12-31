package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules, without Android nor database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), SortOrderStore(FakeDataStore())) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `trims the added text`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `refuses a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even if another has the same text`() {
        viewModel.add("same")
        viewModel.add("other")
        viewModel.add("same")
        viewModel.delete(notes().first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `adds notes that are not pinned`() {
        viewModel.add("Buy milk")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `pins and unpins only the given note, even if another has the same text`() {
        viewModel.add("same")
        viewModel.add("same")
        val (newest, oldest) = notes()

        viewModel.setPinned(oldest, true)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())

        viewModel.setPinned(oldest, false)
        assertEquals(listOf(newest, oldest), notes())
    }

    @Test
    fun `switches between the newest first and the alphabetical order`() {
        viewModel.add("banana")
        viewModel.add("Cherry")
        viewModel.add("apple")
        viewModel.setPinned(notes().single { it.text == "Cherry" }, true)
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("Cherry", "apple", "banana"), texts())

        viewModel.setPinned(notes().single { it.text == "banana" }, true)
        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("banana", "Cherry", "apple"), texts())

        viewModel.add("Aardvark")
        assertEquals(listOf("banana", "Cherry", "Aardvark", "apple"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("Cherry", "banana", "Aardvark", "apple"), texts())
    }

    private fun state(): NotesState = runBlocking { viewModel.state.first { it != null }!! }

    private fun notes() = state().notes

    private fun texts() = notes().map { it.text }

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) {
            notes.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(note: Note) {
            notes.value = notes.value.filter { it.id != note.id }
        }
    }

    private class FakeDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }
}
