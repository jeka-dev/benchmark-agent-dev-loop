package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setFile() {
        file = File(folder.root, "cities.json")
    }

    private fun load() = runBlocking { FileCitiesStore(file).load() }
    private fun save(vararg cities: City) = runBlocking { FileCitiesStore(file).save(cities.toList()) }

    @Test
    fun `nothing is loaded before the first save`() = assertNull(load())

    @Test
    fun `the last cities saved are loaded by another instance`() {
        save(City("Oslo", 1.0))
        save(City("Évreux", 12.4, "rain"), City("Paris", null, "sun"))
        assertEquals(listOf(City("Évreux", 12.4, "rain"), City("Paris", null, "sun")), load())
    }

    @Test
    fun `a damaged file is ignored, then replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertNull(load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a file that can't be written is no error`() {
        file = File(folder.root, "missing/cities.json")
        save(City("Paris", 12.4))
        assertNull(load())
    }
}
