package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class) // for the collator of Android
class NotesViewModelTest {

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var nextId = 1L

        override fun observeAll() = stored
        override suspend fun insert(note: Note) = stored.update { it + note.copy(id = nextId++) }
        override suspend fun setPinned(id: Long, pinned: Boolean) = stored.update {
            it.map { note -> if (note.id == id) note.copy(pinned = pinned) else note }
        }
        override suspend fun delete(id: Long) = stored.update { it.filter { note -> note.id != id } }
    }

    private class FakeSettings : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(FakeNoteDao(), SortOrderStore(FakeSettings()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun state(): NotesState = viewModel.state.first { it != null }!!

    private suspend fun notes() = state().notes

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `is empty at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without its leading and trailing spaces`() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `does nothing when the text is blank`() = runTest {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \n\t "))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val (newest, oldest) = notes()
        viewModel.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        viewModel.add("Note")
        assertFalse(notes().single().pinned)
    }

    @Test
    fun `toggling the pin pins only the given note, then unpins it`() = runTest {
        repeat(2) { viewModel.add("Same") }
        val oldest = notes().last()

        viewModel.togglePin(oldest)
        assertEquals(listOf(oldest.id), notes().filter { it.pinned }.map { it.id })

        viewModel.togglePin(notes().single { it.pinned })
        assertTrue(notes().none { it.pinned })
    }

    @Test
    fun `switching the order sorts the notes, the pinned ones still first`() = runTest {
        listOf("banana", "Zoo", "Apple", "Yak").forEach { viewModel.add(it) }
        listOf("Zoo", "Yak").forEach { text -> viewModel.togglePin(notes().single { it.text == text }) }
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("Yak", "Zoo", "Apple", "banana"), texts())

        viewModel.add("aardvark")
        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("Yak", "Zoo", "aardvark", "Apple", "banana"), texts())

        viewModel.add("Avocado")
        assertEquals(listOf("Yak", "Zoo", "aardvark", "Apple", "Avocado", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("Yak", "Zoo", "Avocado", "aardvark", "Apple", "banana"), texts())
    }
}
