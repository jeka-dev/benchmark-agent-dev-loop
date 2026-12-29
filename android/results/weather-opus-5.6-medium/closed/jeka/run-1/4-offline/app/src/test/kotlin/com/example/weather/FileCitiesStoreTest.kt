package com.example.weather

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCitiesStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setFile() {
        file = File(folder.root, "cities.json")
    }

    @Test
    fun citiesAreReadByAnotherInstance() = runBlocking {
        val cities = listOf(City("Évry", 12.4), City("Oslo", null))

        FileCitiesStore(file).save(cities)

        assertEquals(cities, FileCitiesStore(file).load())
    }

    @Test
    fun theLastCitiesSavedReplaceTheFormerOnes() = runBlocking {
        val store = FileCitiesStore(file)
        store.save(listOf(City("Paris", 12.4), City("Oslo", -3.0)))
        store.save(listOf(City("Rome", 21.5)))

        assertEquals(listOf(City("Rome", 21.5)), store.load())
    }

    @Test
    fun thereIsNoCityBeforeTheFirstSave() = runBlocking {
        assertEquals(emptyList<City>(), FileCitiesStore(file).load())
    }

    @Test
    fun anUnreadableFileIsIgnored() = runBlocking {
        file.writeText("[{\"name\": \"Par")
        assertEquals(emptyList<City>(), FileCitiesStore(file).load())
    }

    @Test
    fun aFileThatCannotBeWrittenIsIgnored() = runBlocking {
        FileCitiesStore(File(folder.root, "missing/cities.json")).save(listOf(City("Paris", 12.4)))
    }
}
