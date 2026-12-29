package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CitiesFileTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    private fun load() = runBlocking { CitiesFile(file).load() }
    private fun save(vararg cities: City) = runBlocking { CitiesFile(file).save(cities.toList()) }

    @Test
    fun `saved cities are read again, with their unknown temperatures`() {
        save(City("Édimbourg", 7.6), City("Oslo", null))
        assertEquals(listOf(City("Édimbourg", 7.6), City("Oslo", null)), load())
    }

    @Test
    fun `only the last cities saved are kept`() {
        save(City("Paris", 12.4), City("Oslo", -3.0))
        save(City("Rome", 21.0))
        assertEquals(listOf(City("Rome", 21.0)), load())
    }

    @Test
    fun `there are no cities before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `a damaged file counts as no cities`() {
        for (content in listOf("", "[{\"name\": \"Par", "{}")) {
            file.writeText(content)
            assertEquals(content, emptyList<City>(), load())
        }
    }

    @Test
    fun `cities that cannot be written are not an error`() {
        runBlocking { CitiesFile(File(folder.root, "missing/cities.json")).save(listOf(City("Paris", 12.4))) }
    }
}
