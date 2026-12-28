package com.example.notes

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the choice of the order of the notes, on their real storage, in files. */
@RunWith(AndroidJUnit4::class)
class SortOrderTest {

    private var storage = Storage()
    private val repository get() = storage.repository

    @After
    fun close() = storage.close()

    private suspend fun order() = repository.notes.first().order

    private suspend fun texts() = repository.notes.first().notes.map { it.text }

    private suspend fun add(vararg texts: String) = texts.forEach { repository.add(it) }

    private suspend fun pin(text: String) =
        repository.setPinned(repository.notes.first().notes.single { it.text == text }, true)

    @Test
    fun `is the newest first at first, then switches each time`() = runBlocking {
        val orders = List(3) { order().also { repository.switchSortOrder() } }
        assertEquals(listOf(SortOrder.NEWEST, SortOrder.A_Z, SortOrder.NEWEST), orders)
    }

    @Test
    fun `sorts alphabetically, ignoring case, and back`() = runBlocking {
        add("banana", "Cherry", "apple", "Date")
        repository.switchSortOrder()
        assertEquals(listOf("apple", "banana", "Cherry", "Date"), texts())
        repository.switchSortOrder()
        assertEquals(listOf("Date", "apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `sorts accented letters next to the plain ones`() = runBlocking {
        add("zoo", "Éclair", "fig", "egg", "eat")
        repository.switchSortOrder()
        assertEquals(listOf("eat", "Éclair", "egg", "fig", "zoo"), texts())
    }

    @Test
    fun `lists the newest first among texts differing only by case`() = runBlocking {
        add("milk", "Milk", "MILK", "bread")
        repository.switchSortOrder()
        assertEquals(listOf("bread", "MILK", "Milk", "milk"), texts())
    }

    @Test
    fun `lists the pinned notes first, in the chosen order too`() = runBlocking {
        add("delta", "Alpha", "charlie", "Bravo")
        pin("delta")
        pin("charlie")
        assertEquals(listOf("charlie", "delta", "Bravo", "Alpha"), texts())
        add("aardvark", "Zulu")
        pin("Zulu")
        repository.switchSortOrder()
        assertEquals(listOf("charlie", "delta", "Zulu", "aardvark", "Alpha", "Bravo"), texts())
    }

    @Test
    fun `is kept once reopened`() = runBlocking {
        add("a", "b")
        repository.switchSortOrder()
        storage.close()
        storage = Storage()
        assertEquals(SortOrder.A_Z, order())
        assertEquals(listOf("a", "b"), texts())
    }

    @Test
    fun `goes back to the newest first when its file is damaged`() = runBlocking {
        val file = getApplicationContext<Context>().preferencesDataStoreFile("settings")
        file.parentFile!!.mkdirs()
        file.writeText("not preferences")
        assertEquals(SortOrder.NEWEST, order())
    }
}
