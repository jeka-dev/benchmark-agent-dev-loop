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

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    /** From another store, as after a restart. */
    private fun load() = runBlocking { FileCityStore(file).load() }

    @Test
    fun `loads the last cities saved, known temperature or not`() {
        save(City("Lyon", 3.0))
        save(City("Évreux", 12.4), City("Oslo", null))

        assertEquals(listOf(City("Évreux", 12.4), City("Oslo", null)), load())
    }

    @Test
    fun `there is no city before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `an unreadable file gives no city, and is replaced by the next save`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())

        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `failing to save is not an error`() {
        runBlocking { FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Paris", 12.4))) }
    }
}
