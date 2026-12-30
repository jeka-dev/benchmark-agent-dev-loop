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

    @Test
    fun `gives the last cities saved, even to another instance`() = runBlocking {
        FileCityStore(file).save(listOf(City("Oslo", 1.0)))
        val cities = listOf(City("Évry", 12.4), City("Berlin", null))
        FileCityStore(file).save(cities)

        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `is empty when nothing was saved`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `is empty when the file is damaged, and can be saved again`() = runBlocking {
        file.writeText("""[{"name": "Par""")
        val store = FileCityStore(file)
        assertEquals(emptyList<City>(), store.load())

        store.save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), store.load())
    }

    @Test
    fun `does not fail when the file cannot be written`() = runBlocking {
        val parent = folder.newFile("not-a-directory")
        val store = FileCityStore(File(parent, "cities.json"))

        store.save(listOf(City("Paris", 12.4)))
        assertEquals(emptyList<City>(), store.load())
    }
}
