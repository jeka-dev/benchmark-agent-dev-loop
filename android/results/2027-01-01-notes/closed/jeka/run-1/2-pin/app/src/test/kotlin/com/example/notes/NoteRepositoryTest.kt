package com.example.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteRepositoryTest {

    private val repository = NoteRepository(FakeNoteDao())

    private suspend fun texts() = repository.notes.first().map { it.text }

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
        val (newest, oldest) = repository.notes.first()
        repository.delete(newest)
        assertEquals(listOf(oldest), repository.notes.first())
    }

    @Test
    fun aNewNoteIsNotPinned() = runBlocking {
        repository.add("Buy milk")
        assertEquals(false, repository.notes.first().single().pinned)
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

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(repository.notes.first().single { it.text == text }, pinned)

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun pinnedThenNewestFirst(): Flow<List<Note>> = notes.map { all ->
            all.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
        }

        override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

        override suspend fun setPinned(id: Long, pinned: Boolean) = notes.update { all ->
            all.map { if (it.id == id) it.copy(pinned = pinned) else it }
        }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
