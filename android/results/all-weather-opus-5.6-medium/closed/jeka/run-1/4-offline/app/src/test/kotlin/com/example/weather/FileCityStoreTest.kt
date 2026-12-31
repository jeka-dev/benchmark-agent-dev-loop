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

    @Test
    fun `cities are found again by another instance`() = runBlocking {
        FileCityStore(file).save(listOf(City("Rome", 1.0)))
        FileCityStore(file).save(listOf(City("Évry", 12.4), City("Oslo", null)))

        assertEquals(listOf(City("Évry", 12.4), City("Oslo", null)), FileCityStore(file).load())
    }

    @Test
    fun `no city when nothing was saved`() = runBlocking {
        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `no city when the file is damaged`() = runBlocking {
        file.writeText("""[{"name": "Par""")

        assertEquals(emptyList<City>(), FileCityStore(file).load())
    }

    @Test
    fun `a failure to write is ignored`() = runBlocking {
        FileCityStore(File(folder.root, "missing/cities.json")).save(listOf(City("Rome", 1.0)))
    }
}
