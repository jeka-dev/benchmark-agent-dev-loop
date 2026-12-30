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
    fun chooseFile() {
        file = File(folder.root, "cities.json")
    }

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `another store reads the last cities saved`() {
        save(City("Rome", 20.5))
        save(City("Évreux", 9.5), City("Oslo", null))
        assertEquals(listOf(City("Évreux", 9.5), City("Oslo", null)), load())
    }

    @Test
    fun `there is no city before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `an unreadable file is ignored, then replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a save that fails is ignored`() {
        file = File(folder.root, "missing/cities.json")
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
