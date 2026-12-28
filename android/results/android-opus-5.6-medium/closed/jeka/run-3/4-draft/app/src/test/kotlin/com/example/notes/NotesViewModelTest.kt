package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrderStore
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

/** Rules of adding and deleting, without Android nor database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, FakeSortOrderStore())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun addTrimsTheText() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun addIgnoresBlankText() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \t\n "))
        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun deleteRemovesOnlyTheGivenNoteAmongIdenticalOnes() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (first, second) = dao.stored.value

        viewModel.delete(first)

        assertEquals(listOf(second), dao.stored.value)
    }

    @Test
    fun togglePinPinsThenUnpinsOnlyTheGivenNote() {
        viewModel.add("Same")
        viewModel.add("Same")

        viewModel.togglePin(dao.stored.value[0])
        assertEquals(listOf(true, false), dao.stored.value.map { it.pinned })

        viewModel.togglePin(dao.stored.value[0])
        assertEquals(listOf(false, false), dao.stored.value.map { it.pinned })
    }

    @Test
    fun theOrderIsTheNewestFirstUntilSwitched() {
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }

        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), shownTexts())
    }

    @Test
    fun switchSortOrderAlternatesBetweenAlphabeticalAndNewest() {
        listOf("banana", "Cherry", "apple").forEach { viewModel.add(it) }

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, state().sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), shownTexts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, state().sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), shownTexts())
    }

    @Test
    fun thePinnedNotesComeFirstInTheChosenOrder() {
        listOf("delta", "Alpha", "charlie", "Bravo").forEach { viewModel.add(it) }
        dao.stored.value.filter { it.text in setOf("delta", "charlie") }.forEach { viewModel.togglePin(it) }
        assertEquals(listOf("charlie", "delta", "Bravo", "Alpha"), shownTexts())

        viewModel.switchSortOrder()
        assertEquals(listOf("charlie", "delta", "Alpha", "Bravo"), shownTexts())

        viewModel.add("able")
        assertEquals(listOf("charlie", "delta", "able", "Alpha", "Bravo"), shownTexts())
    }

    private fun state() = runBlocking { viewModel.state.filterNotNull().first() }

    private fun shownTexts() = state().notes.map { it.text }

    private class FakeSortOrderStore : SortOrderStore {
        override val sortOrder = MutableStateFlow(SortOrder.NEWEST)

        override suspend fun switch() {
            sortOrder.value = sortOrder.value.next()
        }
    }

    private class FakeNoteDao : NoteDao {
        val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        fun texts() = stored.value.map { it.text }

        override fun observePinnedThenNewestFirst(): Flow<List<Note>> = stored.map { notes ->
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
        }

        override suspend fun insert(note: Note) {
            stored.value += note.copy(id = ++lastId)
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            stored.value = stored.value.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun deleteById(id: Long) {
            stored.value = stored.value.filter { it.id != id }
        }
    }
}
