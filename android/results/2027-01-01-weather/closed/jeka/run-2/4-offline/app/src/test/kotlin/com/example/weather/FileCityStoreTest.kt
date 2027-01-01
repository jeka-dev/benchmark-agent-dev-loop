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

    private val file get() = File(folder.root, "cities.json")
    private val cities = listOf(City("Paris", 12.4, "rain"), City("Évry", null, "sun"))

    @Test
    fun citiesAreReadByAnotherInstance() = runBlocking {
        FileCityStore(file).save(cities)

        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun lastSaveWins() = runBlocking {
        val store = FileCityStore(file)
        store.save(cities)
        store.save(cities.take(1))

        assertEquals(cities.take(1), store.load())
        assertEquals(listOf(file), folder.root.listFiles()!!.toList())
    }

    @Test
    fun nothingSavedGivesNoCity() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun unreadableFileGivesNoCity() = runBlocking {
        file.writeText("""[{"name": "Par""")

        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun failedSaveIsIgnored() = runBlocking {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        store.save(cities)

        assertEquals(emptyList<City>(), store.load())
    }
}
