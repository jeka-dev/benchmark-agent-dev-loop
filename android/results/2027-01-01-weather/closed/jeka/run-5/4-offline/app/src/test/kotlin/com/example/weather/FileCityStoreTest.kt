package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }
    private val cities = listOf(City("Évreux", 12.4), City("Oslo", null))

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(cities: List<City>) = runBlocking { FileCityStore(file).save(cities) }

    @Test
    fun `nothing is loaded at first`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `last cities saved are loaded by another instance`() {
        save(listOf(City("Paris", 1.0)))
        save(cities)
        assertEquals(cities, load())
        assertEquals(listOf("cities.json"), folder.root.list()?.toList())
    }

    @Test
    fun `damaged file is ignored, then replaced`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())
        save(cities)
        assertEquals(cities, load())
    }

    @Test
    fun `cities that can't be saved are not an error`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(cities)
    }
}
