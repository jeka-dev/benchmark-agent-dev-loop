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

    private class FakeNoteDao : NoteDao {
        private val notes = MutableStateFlow(emptyList<Note>())
        private var lastId = 0L

        override fun newestFirst(): Flow<List<Note>> = notes.map { all -> all.sortedByDescending { it.id } }

        override suspend fun insert(note: Note) = notes.update { it + note.copy(id = ++lastId) }

        override suspend fun delete(id: Long) = notes.update { all -> all.filter { it.id != id } }
    }
}
