package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `gives the last cities saved after a restart`() = runBlocking {
        val cities = listOf(City("Évry", -3.6, "snow"), City("Lyon", null, "sun"))
        FileCityStore(file).save(listOf(City("Oslo", 1.0)))
        FileCityStore(file).save(cities)

        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `ignores a damaged file, and replaces it`() = runBlocking {
        file.writeText("""[{"name": "Par""")
        val store = FileCityStore(file)
        assertEquals(emptyList<City>(), store.load())

        store.save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), store.load())
    }

    @Test
    fun `a file that can't be written is not an error`() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Paris", 12.4)))

        assertEquals(emptyList<City>(), store.load())
    }
}
