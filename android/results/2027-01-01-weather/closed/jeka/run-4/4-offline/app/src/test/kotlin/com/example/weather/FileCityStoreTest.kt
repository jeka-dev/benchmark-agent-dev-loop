package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setFile() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun citiesAreReadByANewStore() {
        val cities = listOf(City("Évry", 12.5), City("Lyon", null))
        save(cities)
        assertEquals(cities, load())
    }

    @Test
    fun lastCitiesReplaceTheFormerOnes() {
        save(listOf(City("Paris", 12.4), City("Oslo", -3.0)))
        save(listOf(City("Lyon", 15.0)))
        assertEquals(listOf(City("Lyon", 15.0)), load())
    }

    @Test
    fun thereIsNoCityAtFirst() = assertEquals(emptyList<City>(), load())

    @Test
    fun unreadableFileIsIgnored() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun failureToSaveIsIgnored() {
        file = File(folder.root, "missing/cities.json")
        save(listOf(City("Paris", 12.4)))
        assertEquals(emptyList<City>(), load())
    }

    private fun save(cities: List<City>) = runBlocking { FileCityStore(file).save(cities) }

    private fun load() = runBlocking { FileCityStore(file).load() }
}
