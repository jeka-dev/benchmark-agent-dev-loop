package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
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

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private class FakeDao : NoteDao {
        val stored = MutableStateFlow(emptyList<Note>())
        override fun observeAll() = stored.map { it.reversed() }
        override suspend fun insert(note: Note) =
            stored.update { it + note.copy(id = (it.lastOrNull()?.id ?: 0) + 1) }
        override suspend fun setPinned(id: Long, pinned: Boolean) =
            stored.update { notes -> notes.map { if (it.id == id) it.copy(pinned = pinned) else it } }
        override suspend fun delete(id: Long) = stored.update { notes -> notes.filter { it.id != id } }
    }

    private class FakePreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private val dao = FakeDao()
    private val sortOrderStore = SortOrderStore(FakePreferences())
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, sortOrderStore)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun storedTexts() = dao.stored.value.map { it.text }

    @Test
    fun `add stores the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), storedTexts())
    }

    @Test
    fun `add does nothing when the text is blank`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t"))
        assertEquals(emptyList<String>(), storedTexts())
    }

    @Test
    fun `notes are exposed the newest first`() = runBlocking {
        viewModel.add("first")
        viewModel.add("second")
        assertEquals(listOf("second", "first"), viewModel.state.first { it.notes.size == 2 }.notes.map { it.text })
    }

    @Test
    fun `switchSortOrder alternates between the newest first and the alphabetical order`() = runBlocking {
        listOf("banana", "cherry", "Apple").forEach { viewModel.add(it) }
        suspend fun textsIn(order: SortOrder) =
            viewModel.state.first { it.sortOrder == order && it.notes.isNotEmpty() }.notes.map { it.text }

        assertEquals(listOf("Apple", "cherry", "banana"), textsIn(SortOrder.NEWEST))
        viewModel.switchSortOrder()
        assertEquals(listOf("Apple", "banana", "cherry"), textsIn(SortOrder.ALPHABETICAL))
        viewModel.switchSortOrder()
        assertEquals(listOf("Apple", "cherry", "banana"), textsIn(SortOrder.NEWEST))
    }

    @Test
    fun `togglePin pins then unpins only the given note`() {
        viewModel.add("same")
        viewModel.add("same")
        viewModel.togglePin(dao.stored.value.first())
        assertEquals(listOf(true, false), dao.stored.value.map { it.pinned })
        viewModel.togglePin(dao.stored.value.first())
        assertEquals(listOf(false, false), dao.stored.value.map { it.pinned })
    }

    @Test
    fun `delete removes only the given note, even when another has the same text`() {
        viewModel.add("same")
        viewModel.add("same")
        viewModel.delete(dao.stored.value.first())
        assertEquals(listOf(2L), dao.stored.value.map { it.id })
    }
}
