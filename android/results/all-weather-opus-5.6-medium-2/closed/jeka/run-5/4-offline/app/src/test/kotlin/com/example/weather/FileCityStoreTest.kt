package com.example.weather

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FileCityStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    @Test
    fun `gives back the last cities saved, also to a new instance`() = runBlocking {
        val cities = listOf(City("Évry", 12.4), City("Oslo", null))
        FileCityStore(file).save(listOf(City("Rome", 21.0)))
        FileCityStore(file).save(cities)
        assertEquals(cities, FileCityStore(file).load())
    }

    @Test
    fun `has no city before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a damaged file gives no city, and can be replaced`() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        val store = FileCityStore(file)
        assertEquals(emptyList<City>(), store.load())
        store.save(listOf(City("Paris", 12.4)))
        assertEquals(listOf(City("Paris", 12.4)), store.load())
    }

    @Test
    fun `a save that is impossible is ignored`() = runBlocking {
        folder.newFile("file")
        FileCityStore(File(folder.root, "file/cities.json")).save(listOf(City("Paris", 12.4)))
    }
}
