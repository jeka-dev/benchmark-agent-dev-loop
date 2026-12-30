package com.example.notes

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The rules, without Android nor database. */
class NotesViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val dao = FakeNoteDao()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val viewModel by lazy {
        val store = SortOrderStore.open(scope) { File(folder.root, "settings.preferences_pb") }
        NotesViewModel(dao, store, scope)
    }

    @After
    fun close() = scope.cancel()

    @Test
    fun `adds the text without its leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk \n"))
        assertEquals(listOf("Buy  milk"), dao.texts())
    }

    @Test
    fun `does nothing when the text is blank`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add(" \t\n "))
        assertEquals(emptyList<String>(), dao.texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = dao.notes.value
        viewModel.delete(oldest)
        assertEquals(listOf(newest), dao.notes.value)
    }

    @Test
    fun `a new note is not pinned`() {
        viewModel.add("One")
        assertFalse(dao.notes.value.single().pinned)
    }

    @Test
    fun `pins only the given note, then unpins it`() {
        viewModel.add("Same")
        viewModel.add("Same")
        val (newest, oldest) = dao.notes.value
        viewModel.togglePinned(oldest)
        assertEquals(listOf(newest, oldest.copy(pinned = true)), dao.notes.value)
        viewModel.togglePinned(dao.notes.value.last())
        assertEquals(listOf(newest, oldest), dao.notes.value)
    }

    @Test
    fun `shows the notes in the chosen order, the pinned ones first`() {
        listOf("banana", "Cherry", "apple", "Date").forEach(viewModel::add)
        viewModel.togglePinned(dao.notes.value.single { it.text == "banana" })
        viewModel.togglePinned(dao.notes.value.single { it.text == "Date" })
        assertEquals(listOf("Date", "banana", "apple", "Cherry"), shown(SortOrder.NEWEST))
        viewModel.toggleSortOrder()
        assertEquals(listOf("banana", "Date", "apple", "Cherry"), shown(SortOrder.ALPHABETICAL))
        viewModel.toggleSortOrder()
        assertEquals(listOf("Date", "banana", "apple", "Cherry"), shown(SortOrder.NEWEST))
    }

    /** Waits for this order, then gives the texts. */
    private fun shown(order: SortOrder) = runBlocking {
        withTimeout(10_000) { viewModel.state.first { it?.order == order && it.notes.size == dao.notes.value.size } }!!
            .notes.map { it.text }
    }

    private class FakeNoteDao : NoteDao {
        val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        fun texts() = notes.value.map { it.text }

        override fun observeAll(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) = notes.update { listOf(note.copy(id = ++lastId)) + it }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            notes.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
