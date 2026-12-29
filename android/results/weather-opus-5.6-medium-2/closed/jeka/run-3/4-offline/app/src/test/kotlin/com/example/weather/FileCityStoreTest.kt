package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun `another store on the same file reads the last cities saved`() = runBlocking {
        val cities = listOf(City("Évry", 12.4, "rain"), City("Oslo", null, "snow"))
        FileCityStore(file).save(listOf(City("Rome", 21.0)))
        FileCityStore(file).save(cities)

        assertEquals(cities, FileCityStore(file).load())
        assertEquals("no temporary file left", listOf(file), folder.root.listFiles()?.toList())
    }

    @Test
    fun `no city when nothing was saved`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `no city when the file is damaged`() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `cities that can't be saved don't fail`() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Rome", 21.0)))
        assertEquals(emptyList<City>(), store.load())
    }
}
