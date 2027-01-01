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
import kotlinx.coroutines.flow.map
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

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, NoteOrderStore(FakeDataStore()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even if another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Other")
        viewModel.add("Same")
        val newest = notes().first()
        viewModel.delete(newest)
        assertEquals(listOf("Other", "Same"), texts())
    }

    @Test
    fun `a new note is not pinned`() {
        viewModel.add("Buy milk")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `pins then unpins only the given note`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val oldest = notes().last()

        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.id), notes().filter { it.pinned }.map { it.id })

        viewModel.togglePin(notes().single { it.pinned })
        assertTrue(notes().none { it.pinned })
    }

    @Test
    fun `switches the order of the notes, the pinned first`() {
        listOf("banana", "Cherry", "apple", "Zoo", "yak").forEach(viewModel::add)
        notes().filter { it.text in listOf("Zoo", "yak") }.forEach(viewModel::togglePin)
        assertEquals(NoteOrder.NEWEST to listOf("yak", "Zoo", "apple", "Cherry", "banana"), shown())

        viewModel.switchOrder()
        assertEquals(NoteOrder.ALPHABETICAL to listOf("yak", "Zoo", "apple", "banana", "Cherry"), shown())

        viewModel.add("Avocado")
        assertEquals(listOf("yak", "Zoo", "apple", "Avocado", "banana", "Cherry"), shown().second)

        viewModel.switchOrder()
        assertEquals(NoteOrder.NEWEST to listOf("yak", "Zoo", "Avocado", "apple", "Cherry", "banana"), shown())
    }

    private fun shown() = runBlocking {
        viewModel.state.filterNotNull().first().let { it.order to it.notes.map(Note::text) }
    }

    private fun notes() = runBlocking { dao.observeAll().first() }

    private fun texts() = notes().map { it.text }

    private class FakeDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = stored.map { notes ->
            notes.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::id))
        }

        override suspend fun insert(note: Note) {
            stored.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            stored.value = stored.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(id: Long) {
            stored.value = stored.value.filter { it.id != id }
        }
    }
}
