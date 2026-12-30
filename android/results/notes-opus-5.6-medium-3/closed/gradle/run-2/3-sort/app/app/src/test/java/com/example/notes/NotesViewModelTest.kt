package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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

/** The rules of the application, on a DAO and a DataStore in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val viewModel by lazy { NotesViewModel(FakeNoteDao(), NotesSettings(FakeDataStore())) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `there is no note at first`() = test {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `adds the text without its leading and trailing spaces`() = test {
        assertTrue(viewModel.add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `refuses a blank text`() = test {
        for (text in listOf("", "   ", "\n\t ")) assertFalse(viewModel.add(text))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = test {
        for (text in listOf("b", "c", "a")) viewModel.add(text)
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() = test {
        for (text in listOf("same", "other", "same")) viewModel.add(text)
        viewModel.delete(viewModel.state.value!!.notes.first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = test {
        for (text in listOf("a", "b", "c", "d")) viewModel.add(text)
        setPinned("c", true)
        setPinned("a", true)
        assertEquals(listOf("c", "a", "d", "b"), texts())

        viewModel.add("e")
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())
    }

    @Test
    fun `puts an unpinned note back at its place`() = test {
        for (text in listOf("a", "b", "c")) viewModel.add(text)
        setPinned("b", true)
        assertEquals(listOf("b", "c", "a"), texts())
        setPinned("b", false)
        assertEquals(listOf("c", "b", "a"), texts())
    }

    @Test
    fun `switches between the newest first and the alphabetical order`() = test {
        for (text in listOf("banana", "Cherry", "apple")) viewModel.add(text)
        assertEquals(SortOrder.NEWEST, viewModel.state.value?.sortOrder)
        assertEquals(listOf("apple", "Cherry", "banana"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, viewModel.state.value?.sortOrder)
        assertEquals(listOf("apple", "banana", "Cherry"), texts())

        viewModel.add("Avocado")
        assertEquals(listOf("apple", "Avocado", "banana", "Cherry"), texts())

        viewModel.switchSortOrder()
        assertEquals(SortOrder.NEWEST, viewModel.state.value?.sortOrder)
        assertEquals(listOf("Avocado", "apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `lists the pinned notes first in alphabetical order too`() = test {
        for (text in listOf("d", "B", "a", "C")) viewModel.add(text)
        setPinned("d", true)
        setPinned("C", true)
        viewModel.switchSortOrder()
        assertEquals(listOf("C", "d", "a", "B"), texts())
    }

    private fun setPinned(text: String, pinned: Boolean) =
        viewModel.setPinned(viewModel.state.value!!.notes.single { it.text == text }, pinned)

    private fun texts() = viewModel.state.value?.notes?.map { it.text }

    private fun test(body: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        body()
    }
}

private class FakeNoteDao : NoteDao {
    private val notes = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> = notes

    override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        notes.update { list -> list.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun delete(id: Long) = notes.update { list -> list.filter { it.id != id } }
}

private class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        transform(data.value).also { data.value = it }
}
