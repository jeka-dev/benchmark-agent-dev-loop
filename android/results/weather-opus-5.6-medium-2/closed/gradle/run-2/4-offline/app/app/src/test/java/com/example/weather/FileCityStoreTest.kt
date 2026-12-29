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

    private val cities = listOf(City("Évry", 12.4), City("Paris", null))

    @Before
    fun chooseFile() {
        file = File(folder.root, "cities.json")
    }

    /** Each call uses a new store, as when the application was stopped in between. */
    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(cities: List<City>) = runBlocking { FileCityStore(file).save(cities) }

    @Test
    fun `nothing is saved at first`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `cities are read back, even without temperature`() {
        save(cities)
        assertEquals(cities, load())
    }

    @Test
    fun `last cities replace the previous ones`() {
        save(cities)
        save(listOf(City("Rome", 18.5)))
        assertEquals(listOf(City("Rome", 18.5)), load())
    }

    @Test
    fun `damaged file is ignored, and can be replaced`() {
        for (content in listOf("", "[{\"name\": \"Par", "{}")) {
            file.writeText(content)
            assertEquals("for: $content", emptyList<City>(), load())
        }
        save(cities)
        assertEquals(cities, load())
    }

    @Test
    fun `failure to save keeps the previous cities`() {
        save(cities)
        File(file.path + ".partial").mkdir() // cannot be written as a file
        save(listOf(City("Rome", 18.5)))
        assertEquals(cities, load())
    }
}
