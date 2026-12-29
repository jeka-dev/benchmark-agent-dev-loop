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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The rules on the notes, with neither Android nor a database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = NotesViewModel(InMemoryNoteDao(), SortOrderStore(InMemoryPreferences()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun state(): NotesState = runBlocking { viewModel.state.filterNotNull().first() }

    private fun notes(): List<Note> = state().notes

    private fun texts() = notes().map { it.text }

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `adds the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `pins, then unpins, only the given note`() {
        viewModel.add("one")
        viewModel.add("two")
        viewModel.togglePinned(notes().single { it.text == "one" })
        assertEquals(mapOf("one" to true, "two" to false), notes().associate { it.text to it.pinned })
        viewModel.togglePinned(notes().single { it.text == "one" })
        assertEquals(mapOf("one" to false, "two" to false), notes().associate { it.text to it.pinned })
    }

    @Test
    fun `switches between newest and alphabetical`() {
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.add("Avocado")
        viewModel.togglePinned(notes().single { it.text == "Cherry" })
        assertEquals(listOf("Cherry", "apple", "Avocado", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
    }

    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private class InMemoryNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) {
            notes.value = listOf(note.copy(id = ++lastId)) + notes.value
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            notes.value = notes.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(note: Note) {
            notes.value -= note
        }
    }
}
