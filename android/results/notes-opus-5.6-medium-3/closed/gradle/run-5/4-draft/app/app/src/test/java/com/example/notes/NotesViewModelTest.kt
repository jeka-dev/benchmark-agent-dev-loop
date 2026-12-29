package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val dao = FakeNoteDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao, SortOrderStore(InMemoryDataStore()))
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private suspend fun shown() = viewModel.uiState.first { it != null }!!

    private suspend fun shownTexts() = shown().notes.map { it.text }

    @Test
    fun startsEmpty() = runTest {
        assertEquals(emptyList<String>(), shownTexts())
    }

    @Test
    fun addTrimsTheText() = runTest {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), shownTexts())
    }

    @Test
    fun addIgnoresBlankText() = runTest {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("  \n\t "))
        assertEquals(emptyList<String>(), shownTexts())
    }

    @Test
    fun deleteRemovesOnlyThatNoteEvenWhenTextsAreEqual() = runTest {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = dao.notes.value.sortedByDescending { it.id }
        viewModel.delete(newest)
        assertEquals(listOf(oldest), dao.notes.value)
    }

    @Test
    fun aNewNoteIsNotPinned() = runTest {
        viewModel.add("Buy milk")
        assertFalse(dao.notes.value.single().pinned)
    }

    @Test
    fun togglePinnedPinsThenUnpinsOnlyThatNote() = runTest {
        listOf("one", "two", "three").forEach { viewModel.add(it) }
        viewModel.togglePinned(dao.notes.value.first { it.text == "one" })
        assertEquals(listOf("one"), dao.notes.value.filter { it.pinned }.map { it.text })
        assertEquals(listOf("one", "three", "two"), shownTexts())

        viewModel.togglePinned(dao.notes.value.first { it.text == "one" })
        assertEquals(listOf("three", "two", "one"), shownTexts())
    }

    @Test
    fun switchSortOrderReordersTheNotesAndSwitchesBack() = runTest {
        listOf("cherry", "Banana", "apple", "Date").forEach { viewModel.add(it) }
        viewModel.togglePinned(dao.notes.value.first { it.text == "cherry" })
        viewModel.togglePinned(dao.notes.value.first { it.text == "Date" })
        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("Date", "cherry", "apple", "Banana"), shownTexts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.A_TO_Z, shown().sortOrder)
        assertEquals(listOf("cherry", "Date", "apple", "Banana"), shownTexts())

        viewModel.add("avocado")
        assertEquals(listOf("cherry", "Date", "apple", "avocado", "Banana"), shownTexts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, shown().sortOrder)
        assertEquals(listOf("Date", "cherry", "avocado", "apple", "Banana"), shownTexts())
    }

    @Test
    fun aPendingAddSurvivesTheClosingOfTheScreen() = runTest {
        dao.insertDelayMillis = 100
        viewModel.add("Buy milk")
        viewModel.viewModelScope.cancel()
        advanceUntilIdle()
        assertEquals(listOf("Buy milk"), dao.notes.value.map { it.text })
    }
}

private class FakeNoteDao : NoteDao {
    val notes = MutableStateFlow(emptyList<Note>())
    var insertDelayMillis = 0L
    private var lastId = 0L

    override fun observePinnedThenNewestFirst(): Flow<List<Note>> = notes.map { list ->
        list.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }
    }

    override suspend fun insert(note: Note) {
        delay(insertDelayMillis)
        notes.update { it + note.copy(id = ++lastId) }
    }

    override suspend fun delete(id: Long) {
        notes.update { list -> list.filterNot { it.id == id } }
    }
}
private class InMemoryDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

