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
    private val cities = listOf(City("Málaga", 21.7), City("Paris", null))

    private fun load() = runBlocking { FileCityStore(file).load() }

    @Test
    fun `nothing is loaded before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `another instance loads the last cities saved`() {
        runBlocking {
            FileCityStore(file).save(listOf(City("Oslo", 1.0)))
            FileCityStore(file).save(cities)
        }
        assertEquals(cities, load())
    }

    @Test
    fun `damaged file is ignored`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `failure to save is ignored`() {
        runBlocking { FileCityStore(File(folder.root, "missing/cities.json")).save(cities) }
    }
}
