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

    /** A new store each time, as when the application is opened again. */
    private fun load() = runBlocking { FileCityStore(file).load() }
    private fun save(vararg cities: City) =
        runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `gives back the last cities saved`() {
        save(City("Oslo", 1.0))
        save(City("Évreux", 12.4), City("Paris", null))
        assertEquals(listOf(City("Évreux", 12.4), City("Paris", null)), load())
    }

    @Test
    fun `has no city before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `has no city when the file is damaged, and can save again`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())

        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a save that fails is ignored`() {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        runBlocking { store.save(listOf(City("Paris", 12.4))) }
        assertEquals(emptyList<City>(), runBlocking { store.load() })
    }
}
