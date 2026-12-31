package com.example.weather

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "cities.json") }

    @Test
    fun `another store, as after a restart, reads the last cities saved`() = runBlocking {
        val cities = listOf(City("Évry", 12.4, "rain"), City("Oslo", null, "snow"))
        FileCitiesStore(file).save(listOf(City("Paris", 1.0)))
        FileCitiesStore(file).save(cities)

        assertEquals(cities, FileCitiesStore(file).load())
    }

    @Test
    fun `there are no cities before the first ones are saved`() = runBlocking {
        assertNull(FileCitiesStore(file).load())
    }

    @Test
    fun `a damaged file is ignored, then replaced`() = runBlocking {
        file.writeText("[{")
        val store = FileCitiesStore(file)
        assertNull(store.load())

        store.save(listOf(City("Paris", 1.0)))
        assertEquals(listOf(City("Paris", 1.0)), store.load())
    }

    @Test
    fun `cities that can't be written are not a failure`() = runBlocking {
        val store = FileCitiesStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Paris", 1.0)))
        assertNull(store.load())
    }
}
