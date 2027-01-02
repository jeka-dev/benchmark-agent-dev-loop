package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NoteRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository by lazy {
        val dataStore = PreferenceDataStoreFactory.create { File(folder.root, "settings.preferences_pb") }
        NoteRepository(FakeNoteDao(), SortOrderStore(dataStore))
    }

    private suspend fun notes() = repository.sortedNotes.first().notes

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun startsEmpty() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun addTrimsTheText() = runBlocking {
        repository.add("  Buy  milk ")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun addIgnoresBlankText() = runBlocking {
        repository.add("")
        repository.add("  \n\t ")
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun deleteRemovesOnlyTheGivenNote() = runBlocking {
        repeat(2) { repository.add("Same") }
        val (newest, oldest) = notes()
        repository.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun aNewNoteIsNotPinned() = runBlocking {
        repository.add("Buy milk")
        assertEquals(false, notes().single().pinned)
    }

    @Test
    fun pinnedNotesComeFirstThenTheNewestFirstInEachGroup() = runBlocking {
        listOf("1", "2", "3", "4").forEach { repository.add(it) }
        setPinned("3", true)
        setPinned("1", true)
        assertEquals(listOf("3", "1", "4", "2"), texts())
        repository.add("5")
        assertEquals(listOf("3", "1", "5", "4", "2"), texts())
    }

    @Test
    fun anUnpinnedNoteGoesBackToItsPlace() = runBlocking {
        listOf("1", "2", "3").forEach { repository.add(it) }
        setPinned("2", true)
        setPinned("2", false)
        assertEquals(listOf("3", "2", "1"), texts())
    }

    @Test
    fun switchingTheOrderSortsTheNotes() = runBlocking {
        listOf("b", "C", "a", "d").forEach { repository.add(it) }
        setPinned("d", true)
        setPinned("C", true)
        assertEquals(SortOrder.NEWEST, repository.sortedNotes.first().order)
        assertEquals(listOf("d", "C", "a", "b"), texts())
        repository.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, repository.sortedNotes.first().order)
        assertEquals(listOf("C", "d", "a", "b"), texts())
        repository.switchSortOrder()
        assertEquals(listOf("d", "C", "a", "b"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(notes().single { it.text == text }, pinned)

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun all(): Flow<List<Note>> = notes

        override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) = notes.update { all ->
            all.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
