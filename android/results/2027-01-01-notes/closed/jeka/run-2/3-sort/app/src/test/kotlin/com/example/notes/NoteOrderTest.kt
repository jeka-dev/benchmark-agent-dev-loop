package com.example.notes

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The orders, and the real DataStore in a file, without Android. */
class NoteOrderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @Test
    fun `alphabetical order ignores case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), sorted("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `alphabetical order puts accented letters with the others`() {
        assertEquals(listOf("eau", "Été", "zoo"), sorted("zoo", "Été", "eau"))
    }

    @Test
    fun `texts that differ only by case stay the newest first`() {
        assertEquals(listOf("MILK", "milk", "Milk"), sorted("MILK", "milk", "Milk"))
    }

    @Test
    fun `alphabetical order keeps the pinned notes first, sorted too`() {
        val notes = listOf(
            Note(4, "b", pinned = true),
            Note(2, "Z", pinned = true),
            Note(1, "a", pinned = true),
            Note(5, "d"),
            Note(3, "B"),
        )
        assertEquals(listOf("a", "b", "Z", "B", "d"), NoteOrder.ALPHABETICAL.sort(notes).map { it.text })
    }

    @Test
    fun `is the newest first at first, and switches`() = withStore {
        assertEquals(NoteOrder.NEWEST, it.order.first())
        it.switch()
        assertEquals(NoteOrder.ALPHABETICAL, it.order.first())
        it.switch()
        assertEquals(NoteOrder.NEWEST, it.order.first())
    }

    @Test
    fun `the choice is kept when opened again`() {
        withStore { it.switch() }
        withStore {
            assertEquals(NoteOrder.ALPHABETICAL, it.order.first())
            it.switch()
        }
        withStore { assertEquals(NoteOrder.NEWEST, it.order.first()) }
    }

    @Test
    fun `a corrupted file gives the order by default`() {
        file.writeBytes(ByteArray(20) { -1 })
        withStore {
            assertEquals(NoteOrder.NEWEST, it.order.first())
            it.switch()
            assertEquals(NoteOrder.ALPHABETICAL, it.order.first())
        }
    }

    /** @param texts the newest first. */
    private fun sorted(vararg texts: String) = NoteOrder.ALPHABETICAL
        .sort(texts.mapIndexed { i, text -> Note(texts.size - i.toLong(), text) })
        .map { it.text }

    private fun withStore(block: suspend (NoteOrderStore) -> Unit) = runBlocking {
        val job = Job()
        try {
            block(NoteOrderStore.open(file, CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }
}
