package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

/** The rules, on a real Room database stored in a file. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NotesViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: NotesDatabase
    private lateinit var viewModel: NotesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        start()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun start() {
        database = NotesDatabase.open(context)
        viewModel = NotesViewModel(database.noteDao())
    }

    private fun stored() = runBlocking { database.noteDao().observeNewestFirst().first() }

    /** Waits until the view model exposes exactly these texts, in this order. */
    private fun awaitTexts(vararg texts: String) = runBlocking {
        withTimeout(10_000) { viewModel.notes.first { notes -> notes.map { it.text } == texts.toList() } }
    }

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<Note>(), stored())
    }

    @Test
    fun `adds a note without leading and trailing spaces`() {
        assertTrue(viewModel.add("  Buy  milk "))
        awaitTexts("Buy  milk")
    }

    @Test
    fun `ignores a blank text`() {
        assertFalse(viewModel.add(""))
        assertFalse(viewModel.add("   \n\t"))
        assertTrue(viewModel.add("After"))
        awaitTexts("After")
    }

    @Test
    fun `lists the newest first`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        awaitTexts("Second", "First")
        viewModel.add("Third")
        awaitTexts("Third", "Second", "First")
    }

    @Test
    fun `a note added after deleting the newest is still first`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        viewModel.delete(awaitTexts("Second", "First").first())
        awaitTexts("First")
        viewModel.add("Third")
        awaitTexts("Third", "First")
    }

    @Test
    fun `deletes only the given note, even when another has the same text`() {
        viewModel.add("Same")
        awaitTexts("Same")
        viewModel.add("Same")
        val (newest, oldest) = awaitTexts("Same", "Same")
        viewModel.delete(newest)
        awaitTexts("Same")
        assertEquals(listOf(oldest), stored())
    }

    @Test
    fun `notes are still there after a restart`() {
        viewModel.add("First")
        awaitTexts("First")
        viewModel.add("Second")
        awaitTexts("Second", "First")

        database.close()
        start()

        awaitTexts("Second", "First")
    }
}
