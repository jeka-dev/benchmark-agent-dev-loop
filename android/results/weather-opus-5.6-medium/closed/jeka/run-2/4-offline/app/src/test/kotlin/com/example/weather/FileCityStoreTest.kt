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

    @Test
    fun `cities are found again by another run of the application, unknown temperatures included`() = runBlocking {
        val cities = listOf(City("Paris", 12.4), City("Évry", null))
        FileCityStore(file).save(listOf(City("Rome", 21.5)))
        FileCityStore(file).save(cities)
        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `there is no city before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a damaged file is ignored, then replaced`() = runBlocking {
        file.writeText("""[{"name": "Par""")
        val store = FileCityStore(file)
        assertEquals(emptyList<City>(), store.load())
        store.save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), store.load())
    }

    @Test
    fun `a save that fails is ignored`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Paris", 12.4)))
    }
}
