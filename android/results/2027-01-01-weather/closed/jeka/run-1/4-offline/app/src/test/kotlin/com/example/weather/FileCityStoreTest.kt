package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    @Test
    fun `has no city at first`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `another instance reads the last cities saved`() = runBlocking {
        val last = listOf(City("Évreux", 12.4), City("Oslo", null))
        FileCityStore(file).save(listOf(City("Rome", 20.6)))
        FileCityStore(file).save(last)
        assertEquals(last, FileCityStore(file).load())
    }

    @Test
    fun `a damaged file gives no city, and can be replaced`() = runBlocking {
        file.writeText("[{\"name\":")
        val store = FileCityStore(file)
        assertEquals(emptyList<City>(), store.load())
        store.save(listOf(City("Oslo", 1.0)))
        assertEquals(listOf(City("Oslo", 1.0)), store.load())
    }

    @Test
    fun `cities that can't be saved are not an error`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Oslo", 1.0)))
    }
}
