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

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `there is no city before the first save`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `another instance reads the last cities saved, even without temperature`() {
        save(City("Rome", 18.2, "sun"))
        save(City("Évora", 21.5, "sun"), City("Oslo", null, "snow"))
        assertEquals(listOf(City("Évora", 21.5, "sun"), City("Oslo", null, "snow")), load())
    }

    @Test
    fun `an unreadable file gives no city, and can be replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a save that fails is ignored`() {
        folder.delete()
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
