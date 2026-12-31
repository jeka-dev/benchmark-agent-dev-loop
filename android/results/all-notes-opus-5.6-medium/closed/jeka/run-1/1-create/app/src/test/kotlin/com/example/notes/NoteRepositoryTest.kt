package com.example.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules of the notes, without any Android class. */
class NoteRepositoryTest {

    private val repository = NoteRepository(FakeNoteDao())

    private suspend fun texts() = repository.notes.first().map { it.text }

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
        repository.delete(repository.notes.first().first())
        assertEquals(listOf("other", "same"), texts())
    }

    private class FakeNoteDao : NoteDao {
        private val stored = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun observeNewestFirst(): Flow<List<Note>> = stored.map { all -> all.sortedByDescending { it.id } }

        override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

        override suspend fun delete(id: Long) = stored.update { all -> all.filter { it.id != id } }
    }
}
