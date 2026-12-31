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

    /** A new store each time, as when the application starts again. */
    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `no city at first`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `gives back the last cities saved`() {
        save(City("Oslo", 1.0))
        save(City("Évry", 12.4), City("Paris", null))
        assertEquals(listOf(City("Évry", 12.4), City("Paris", null)), load())
    }

    @Test
    fun `no city when the file is damaged, until the next save`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())
        save(City("Oslo", 1.0))
        assertEquals(listOf(City("Oslo", 1.0)), load())
    }

    @Test
    fun `a save that is impossible is ignored`() {
        runBlocking { FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Oslo", 1.0))) }
    }
}
