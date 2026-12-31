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

    /** A new store each time, as when the app is started again. */
    private fun load() = runBlocking { FileCityStore(file).load() }
    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `nothing is saved at first`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `gives the last cities saved, also without temperature`() {
        save(City("Oslo", 1.0))
        save(City("Málaga", 25.4, "sun"), City("Bern", null))

        assertEquals(listOf(City("Málaga", 25.4, "sun"), City("Bern", null)), load())
    }

    @Test
    fun `damaged file is ignored, then replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())

        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `failure to save is not fatal`() {
        file = File(folder.root, "missing/cities.json")
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
