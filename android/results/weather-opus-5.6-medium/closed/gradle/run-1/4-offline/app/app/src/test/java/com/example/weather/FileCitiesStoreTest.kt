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

    private fun load() = runBlocking { FileCitiesStore(file).load() }
    private fun save(vararg cities: City) = runBlocking { FileCitiesStore(file).save(cities.toList()) }

    @Test
    fun `has no city at first`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `gives back the last cities saved, even without temperature`() {
        save(City("Rome", 18.6))
        save(City("Zürich", -0.4), City("Paris", null))
        assertEquals(listOf(City("Zürich", -0.4), City("Paris", null)), load())
    }

    @Test
    fun `an unreadable file is as no city, and can be replaced`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `being unable to save is not an error`() {
        val store = FileCitiesStore(File(folder.root, "missing/cities.json"))
        runBlocking { store.save(listOf(City("Paris", 12.4))) }
        assertEquals(emptyList<City>(), runBlocking { store.load() })
    }
}
