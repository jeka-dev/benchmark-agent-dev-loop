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
    private val cities = listOf(City("Évry", 12.4, "rain"), City("Oslo", null, "snow"))

    @Test
    fun `cities are found by another store, as after a restart`() = runBlocking {
        FileCityStore(file).save(listOf(City("Rome", 20.5)))
        FileCityStore(file).save(cities)
        assertEquals(cities, FileCityStore(file).load())
        assertEquals(listOf("cities.json"), folder.root.list()!!.toList())
    }

    @Test
    fun `there are no cities before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a damaged file is ignored`() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a failure to write is ignored`() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(cities)
        assertEquals(emptyList<City>(), store.load())
    }
}
