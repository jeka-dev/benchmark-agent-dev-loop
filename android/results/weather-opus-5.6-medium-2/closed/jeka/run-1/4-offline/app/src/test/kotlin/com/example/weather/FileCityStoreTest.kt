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

    /** A new one each time, as after the application was stopped. */
    private fun store() = FileCityStore(file)

    @Test
    fun `saved cities are loaded after a restart`() = runBlocking {
        val cities = listOf(City("Évreux", 12.4, "rain"), City("Oslo", null, "snow"), City("Rome", 20.0))
        store().save(listOf(City("Paris", 1.0)))
        store().save(cities)

        assertEquals(cities, store().load())
    }

    @Test
    fun `there are no cities before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), store().load())
    }

    @Test
    fun `an unreadable file gives no cities`() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), store().load())
    }

    @Test
    fun `cities that can't be written are ignored`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Paris", 1.0)))
    }
}
