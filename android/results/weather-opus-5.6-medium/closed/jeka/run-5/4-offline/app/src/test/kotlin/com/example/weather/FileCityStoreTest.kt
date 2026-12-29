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
    fun setUp() {
        file = File(folder.root, "cities.json")
    }

    private fun save(cities: List<City>) = runBlocking { FileCityStore(file).save(cities) }
    private fun load() = runBlocking { FileCityStore(file).load() }

    @Test
    fun `reads the last cities saved, with or without temperature`() {
        save(listOf(City("Rome", 20.0)))
        val last = listOf(City("Évry", 12.4), City("Oslo", null))
        save(last)
        assertEquals(last, load())
    }

    @Test
    fun `there is no city before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `an unreadable file is as no city, and can be replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a save that fails is ignored`() {
        file = File(folder.root, "missing/cities.json")
        save(listOf(City("Paris", 12.4)))
        assertEquals(emptyList<City>(), load())
    }
}
