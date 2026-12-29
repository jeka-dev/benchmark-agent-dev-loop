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

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `is empty the first time`() = assertEquals(emptyList<City>(), load())

    @Test
    fun `another instance reads the last cities saved`() {
        save(PARIS)
        save(OSLO, City("Berlin", null, "fog"))
        assertEquals(listOf(OSLO, City("Berlin", null, "fog")), load())
        assertEquals(listOf("cities.json"), folder.root.list()!!.toList())
    }

    @Test
    fun `an unreadable file is as no file, and can be replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(PARIS)
        assertEquals(listOf(PARIS), load())
    }

    @Test
    fun `cities that can't be written are ignored`() {
        val store = FileCityStore(File(folder.root, "missing/cities.json"))
        runBlocking { store.save(listOf(PARIS)) }
        assertEquals(emptyList<City>(), runBlocking { store.load() })
    }
}
