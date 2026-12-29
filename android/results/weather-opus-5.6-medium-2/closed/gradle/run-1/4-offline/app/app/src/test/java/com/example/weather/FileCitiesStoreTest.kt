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
    fun setFile() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun `the last cities saved are read by another store, after a restart`() = runBlocking {
        FileCitiesStore(file).save(listOf(City("Bern", 4.0)))
        val last = listOf(City("Évreux", 12.4), City("Oslo", null))
        FileCitiesStore(file).save(last)

        assertEquals(last, FileCitiesStore(file).load())
    }

    @Test
    fun `there are no cities before the first save`() = runBlocking {
        assertEquals(emptyList<City>(), FileCitiesStore(file).load())
    }

    @Test
    fun `a damaged file gives no cities`() = runBlocking {
        for (content in listOf("", "[{\"name\":", "{}")) {
            file.writeText(content)
            assertEquals(emptyList<City>(), FileCitiesStore(file).load())
        }
    }

    @Test
    fun `a save that fails is ignored`() = runBlocking {
        val store = FileCitiesStore(File(folder.root, "missing/cities.json"))
        store.save(listOf(City("Bern", 4.0)))
        assertEquals(emptyList<City>(), store.load())
    }
}
