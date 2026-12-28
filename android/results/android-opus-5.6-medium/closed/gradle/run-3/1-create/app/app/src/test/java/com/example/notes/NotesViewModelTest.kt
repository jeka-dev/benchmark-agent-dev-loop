package com.example.notes

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The rules of the notes, on a real Room database. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesViewModelTest {

    private lateinit var database: NotesDatabase
    private lateinit var viewModel: NotesViewModel

    /** The job sharing the notes, which never completes, unlike the writes. */
    private lateinit var permanentJobs: List<Job>

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java).build()
        viewModel = NotesViewModel(database.noteDao())
        permanentJobs = viewModelJobs()
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `there is no note at first`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note comes first`() {
        add("one")
        add("two")
        add("three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `a note loses its leading and trailing spaces only`() {
        assertTrue(add("  Buy  milk "))
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `a blank text is refused`() {
        assertFalse(add(""))
        assertFalse(add("   "))
        assertFalse(add(" \n\t"))
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deleting a note leaves the others, even with the same text`() {
        add("same")
        add("other")
        add("same")
        val newest = stored().first()

        viewModel.delete(newest)
        finishWrites()

        assertEquals(listOf("other", "same"), texts())
        assertFalse(newest in stored())
    }

    @Test
    fun `a note added after deleting the newest still comes first`() {
        add("one")
        add("two")
        viewModel.delete(stored().first())
        finishWrites()
        add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `the state exposes the stored notes`() = runBlocking {
        add("one")
        add("two")
        val shown = withTimeout(10_000) { viewModel.notes.first { it.size == 2 } }
        assertEquals(listOf("two", "one"), shown.map { it.text })
    }

    private fun add(text: String): Boolean = viewModel.add(text).also { finishWrites() }

    private fun finishWrites() = runBlocking {
        withTimeout(10_000) { viewModelJobs().filter { it !in permanentJobs }.joinAll() }
    }

    private fun viewModelJobs(): List<Job> =
        viewModel.viewModelScope.coroutineContext.job.children.toList()

    private fun stored(): List<Note> = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts(): List<String> = stored().map { it.text }
}
