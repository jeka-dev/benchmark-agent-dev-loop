package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    /** A new instance each time, as when the application starts again. */
    private fun load() = runBlocking { FileCitiesStore(file).load() }
    private fun save(vararg cities: City) = runBlocking { FileCitiesStore(file).save(cities.toList()) }

    @Test
    fun `there is no city before the first save`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `loads the last cities saved`() {
        save(City("Paris", 12.4))
        save(City("Évreux", -3.6), City("Oslo", null))
        assertEquals(listOf(City("Évreux", -3.6), City("Oslo", null)), load())
    }

    @Test
    fun `a damaged file gives no city, and can be replaced`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a file that can't be written is not an error`() {
        file.mkdir()
        File(file, "child").createNewFile()
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
