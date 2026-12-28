package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.NotesRepository
import com.example.notes.data.SortOrder
import com.example.notes.data.sortedInOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules on the notes, in plain JVM code. */
class NotesRepositoryTest {
    private val repository = NotesRepository(FakeNoteDao())

    private suspend fun notes() = repository.notes.first().sortedInOrder(SortOrder.NEWEST)

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `there are no notes at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `leading and trailing spaces are removed, inner ones are kept`() = runTest {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `blank texts are ignored`() = runTest {
        listOf("", "   ", "\n\t ").forEach { repository.add(it) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deleting one of two identical notes keeps the other`() = runTest {
        repository.add("Same")
        repository.add("Same")
        val (newest, oldest) = notes()
        repository.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    @Test
    fun `a new note is not pinned`() = runTest {
        repository.add("Note")
        assertEquals(listOf(false), notes().map { it.pinned })
    }

    @Test
    fun `pinning one of two identical notes leaves the other`() = runTest {
        repository.add("Same")
        repository.add("Same")
        val (newest, oldest) = notes()
        repository.setPinned(oldest, true)
        assertEquals(listOf(oldest.copy(pinned = true), newest), notes())
    }
}

private class FakeNoteDao : NoteDao {
    private val stored = MutableStateFlow(emptyList<Note>())
    private var lastId = 0L

    override fun observeAll(): Flow<List<Note>> = stored

    override suspend fun insert(note: Note) = stored.update { it + note.copy(id = ++lastId) }

    override suspend fun setPinned(id: Long, pinned: Boolean) = stored.update { notes ->
        notes.map { if (it.id == id) it.copy(pinned = pinned) else it }
    }

    override suspend fun deleteById(id: Long) =
        stored.update { notes -> notes.filterNot { it.id == id } }
}
