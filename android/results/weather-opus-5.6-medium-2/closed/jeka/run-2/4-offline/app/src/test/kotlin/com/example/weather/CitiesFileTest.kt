package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CitiesFileTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }
    private val cities = listOf(City("Évreux", 12.4), City("Oslo", null))

    @Test
    fun `there is no city before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), CitiesFile(file).load())
    }

    @Test
    fun `the last cities saved are found by another instance`() = runBlocking {
        CitiesFile(file).save(listOf(City("Rome", 21.0)))
        CitiesFile(file).save(cities)

        assertEquals(cities, CitiesFile(file).load())
    }

    @Test
    fun `a damaged file counts as no city, and can be replaced`() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), CitiesFile(file).load())

        CitiesFile(file).save(cities)
        assertEquals(cities, CitiesFile(file).load())
    }

    @Test
    fun `an impossible save is ignored`() = runBlocking {
        CitiesFile(File(folder.root, "missing/cities.json")).save(cities)
    }
}
