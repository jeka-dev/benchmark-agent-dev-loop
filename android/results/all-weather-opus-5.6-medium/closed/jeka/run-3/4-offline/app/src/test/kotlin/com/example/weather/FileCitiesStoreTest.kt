package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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

    @Test
    fun `nothing saved gives no city`() = runBlocking {
        assertEquals(emptyList<City>(), FileCitiesStore(file).load())
    }

    @Test
    fun `another start reads the last cities saved`() = runBlocking {
        val cities = listOf(City("Évry", 12.4), City("Oslo", null))
        FileCitiesStore(file).save(listOf(City("Rome", 21.5)))
        FileCitiesStore(file).save(cities)
        assertEquals(cities, FileCitiesStore(file).load())
        assertArrayEquals("no temporary file left", arrayOf("cities.json"), folder.root.list())
    }

    @Test
    fun `damaged file gives no city, and can be replaced`() = runBlocking {
        val store = FileCitiesStore(file)
        for (content in listOf("", """[{"name": "Par""", "{}")) {
            file.writeText(content)
            assertEquals(emptyList<City>(), store.load())
        }
        store.save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), store.load())
    }

    @Test
    fun `failure to save is ignored`() = runBlocking {
        val store = FileCitiesStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Paris", 12.4)))
        assertEquals(emptyList<City>(), store.load())
    }
}
