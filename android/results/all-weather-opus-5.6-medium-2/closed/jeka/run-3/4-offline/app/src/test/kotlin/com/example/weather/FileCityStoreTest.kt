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

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `another instance reads the last cities saved`() {
        save(City("Rome", 20.0))
        save(City("Évora", 12.4), City("Oslo", null))
        assertEquals(listOf(City("Évora", 12.4), City("Oslo", null)), load())
    }

    @Test
    fun `nothing saved is an empty list`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `unreadable file is an empty list, and can be replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(City("Rome", 20.0))
        assertEquals(listOf(City("Rome", 20.0)), load())
    }

    @Test
    fun `failure to save is ignored`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Rome", 20.0)))
    }
}
