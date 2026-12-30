package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(folder.root, "cities.json")
    }

    private fun load() = runBlocking { FileCitiesStore(file).load() }
    private fun save(vararg cities: City) =
        runBlocking { FileCitiesStore(file).save(cities.toList()) }

    @Test
    fun `there are no cities at first`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `keeps the last cities saved`() {
        save(City("Rome", 20.0), City("Paris", 1.0))
        save(City("Évreux", 12.4), City("Oslo", null))

        assertEquals(listOf(City("Évreux", 12.4), City("Oslo", null)), load())
        assertEquals(listOf("cities.json"), folder.root.list()?.toList())
    }

    @Test
    fun `an unreadable file is as no cities, and is replaced`() {
        file.writeText("""[{"name": "Par""")
        assertEquals(emptyList<City>(), load())

        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a failure to save is ignored`() {
        file = File(folder.root, "missing/cities.json")
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
