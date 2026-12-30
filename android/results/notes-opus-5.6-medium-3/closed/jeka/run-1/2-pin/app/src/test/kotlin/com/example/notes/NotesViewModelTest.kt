package com.example.notes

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

    private val dao = FakeDao()
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = NotesViewModel(dao)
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
        assertEquals(listOf("second", "first"), viewModel.notes.first { it.size == 2 }.map { it.text })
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
