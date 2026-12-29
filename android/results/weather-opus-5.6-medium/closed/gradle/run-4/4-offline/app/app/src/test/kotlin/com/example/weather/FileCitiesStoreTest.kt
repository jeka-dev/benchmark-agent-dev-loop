package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    private fun save(vararg cities: City) = runBlocking { FileCitiesStore(file).save(cities.toList()) }

    /** From a new store, as after the application was stopped. */
    private fun load() = runBlocking { FileCitiesStore(file).load() }

    @Test
    fun `there are no cities at first`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `keeps the cities, even those without temperature`() {
        save(City("Évora", 21.5), City("Paris", null))
        assertEquals(listOf(City("Évora", 21.5), City("Paris", null)), load())
    }

    @Test
    fun `keeps only the last cities`() {
        save(City("Paris", 12.4), City("Oslo", -3.6))
        save(City("Lima", 19.0))
        assertEquals(listOf(City("Lima", 19.0)), load())
    }

    @Test
    fun `an unreadable file is as no cities, and can be replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())

        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `cities that cannot be written are not an error`() {
        folder.delete()
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
