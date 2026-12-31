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

    private val cities = listOf(City("Évreux", 12.4, "rain"), City("Oslo", null, "snow"))

    @Before
    fun start() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun `there are no cities before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `another instance reads the last cities saved`() = runBlocking {
        FileCityStore(file).save(listOf(City("Paris", 1.0)))
        FileCityStore(file).save(cities)
        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `a damaged file is the same as no cities, and can be replaced`() = runBlocking {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), FileCityStore(file).load())
        FileCityStore(file).save(cities)
        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `a save that fails is ignored`() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(cities)
        assertEquals(emptyList<City>(), store.load())
    }
}
