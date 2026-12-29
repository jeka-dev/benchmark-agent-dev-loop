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

    @Test
    fun `the last cities saved are loaded by another run of the application`() = runBlocking {
        FileCityStore(file).save(listOf(City("Lyon", 15.0)))
        val cities = listOf(City("Évry", 12.4), City("Paris", null))
        FileCityStore(file).save(cities)

        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `there are no cities before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a damaged file is ignored`() = runBlocking {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a failure to save is ignored`() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Paris", 12.4)))
        assertEquals(emptyList<City>(), store.load())
    }
}
