package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    private fun load() = runBlocking { FileCityStore(file).load() }

    private fun save(vararg cities: City) = runBlocking { FileCityStore(file).save(cities.toList()) }

    @Test
    fun `there are no cities before the first save`() {
        assertEquals(emptyList<City>(), load())
    }

    @Test
    fun `the last cities saved are read by another instance, even without temperature`() {
        save(City("Paris", 12.4))
        save(City("Évry", -3.6), City("Brest", null))
        assertEquals(listOf(City("Évry", -3.6), City("Brest", null)), load())
    }

    @Test
    fun `a damaged file is ignored, then replaced`() {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), load())
        save(City("Paris", 12.4))
        assertEquals(listOf(City("Paris", 12.4)), load())
    }

    @Test
    fun `a file that can't be written is not an error`() {
        file.parentFile!!.deleteRecursively()
        file.parentFile!!.writeText("not a directory")
        save(City("Paris", 12.4))
        assertEquals(emptyList<City>(), load())
    }
}
