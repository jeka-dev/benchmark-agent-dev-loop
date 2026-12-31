package com.example.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules of the notes, without any Android class. */
class NoteRepositoryTest {

    private val repository = NoteRepository(FakeNoteDao(), SortSettings(FakePreferences()))

    private suspend fun texts() = repository.notes.first().items.map { it.text }

    @Test
    fun isEmptyAtFirst() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun addTrimsTheText() = runTest {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun addIgnoresBlankText() = runTest {
        repository.add("")
        repository.add("  \t\n ")
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun notesAreNewestFirst() = runTest {
        listOf("b", "c", "a").forEach { repository.add(it) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun deleteRemovesOnlyTheGivenNote() = runTest {
        listOf("same", "other", "same").forEach { repository.add(it) }
        repository.delete(repository.notes.first().items.first())
        assertEquals(listOf("other", "same"), texts())
    }

    private suspend fun note(text: String) = repository.notes.first().items.first { it.text == text }

    @Test
    fun aNewNoteIsNotPinned() = runTest {
        repository.add("a")
        assertEquals(false, note("a").pinned)
    }

    @Test
    fun pinnedNotesComeFirstThenNewestFirstInEachGroup() = runTest {
        listOf("a", "b", "c", "d").forEach { repository.add(it) }
        // The order of the pinning does not matter
        repository.setPinned(note("c"), true)
        repository.setPinned(note("a"), true)
        assertEquals(listOf("c", "a", "d", "b"), texts())
        repository.add("e")
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())
    }

    @Test
    fun anUnpinnedNoteGoesBackToItsPlace() = runTest {
        listOf("a", "b", "c").forEach { repository.add(it) }
        repository.setPinned(note("b"), true)
        assertEquals(listOf("b", "c", "a"), texts())
        repository.setPinned(note("b"), false)
        assertEquals(listOf("c", "b", "a"), texts())
    }

    @Test
    fun pinChangesOnlyTheGivenNote() = runTest {
        repeat(2) { repository.add("same") }
        val oldest = repository.notes.first().items.last()
        repository.setPinned(oldest, true)
        assertEquals(listOf(oldest.id), repository.notes.first().items.filter { it.pinned }.map { it.id })
    }

    @Test
    fun orderIsNewestAtFirstAndSwitches() = runTest {
        assertEquals(SortOrder.NEWEST, repository.notes.first().order)
        repository.switchOrder()
        assertEquals(SortOrder.ALPHABETICAL, repository.notes.first().order)
        repository.switchOrder()
        assertEquals(SortOrder.NEWEST, repository.notes.first().order)
    }

    @Test
    fun alphabeticalOrderIgnoresCase() = runTest {
        listOf("banana", "Cherry", "apple", "Banana split", "Élan", "fig", "APRICOT").forEach { repository.add(it) }
        repository.switchOrder()
        assertEquals(listOf("apple", "APRICOT", "banana", "Banana split", "Cherry", "Élan", "fig"), texts())
        repository.switchOrder()
        assertEquals(listOf("APRICOT", "fig", "Élan", "Banana split", "apple", "Cherry", "banana"), texts())
    }

    @Test
    fun notesThatDifferOnlyByCaseAreNewestFirst() = runTest {
        listOf("milk", "Milk", "MILK").forEach { repository.add(it) }
        repository.switchOrder()
        assertEquals(listOf("MILK", "Milk", "milk"), texts())
    }

    @Test
    fun pinnedNotesComeFirstInAlphabeticalOrderToo() = runTest {
        listOf("b", "D", "a", "C").forEach { repository.add(it) }
        repository.setPinned(note("D"), true)
        repository.setPinned(note("b"), true)
        repository.switchOrder()
        assertEquals(listOf("b", "D", "a", "C"), texts())
        repository.switchOrder()
        assertEquals(listOf("D", "b", "C", "a"), texts())
    }

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeAll(): Flow<List<Note>> = stored

        override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) =
            stored.update { all -> all.map { if (it.id == id) it.copy(pinned = pinned) else it } }

        override suspend fun delete(id: Long) = stored.update { all -> all.filter { it.id != id } }
    }
}
