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
    fun setFile() {
        file = File(folder.root, "cities.json")
    }

    /** A new store each time, as when the application starts again. */
    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `there is no city at first`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `saved cities are found by another store`() {
        save(City("Málaga", 21.4), City("Paris", null))
        assertEquals(listOf(City("Málaga", 21.4), City("Paris", null)), load())
    }

    @Test
    fun `last cities saved replace the former ones`() {
        save(City("Paris", 12.4), City("Oslo", 1.0))
        save(City("Rome", 20.0))
        assertEquals(listOf(City("Rome", 20.0)), load())
    }

    @Test
    fun `file that cannot be read counts as no city`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `failure to save is not an error`() {
        file = File(folder.root, "missing/cities.json")
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
