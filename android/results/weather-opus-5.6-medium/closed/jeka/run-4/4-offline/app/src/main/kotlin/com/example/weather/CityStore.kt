package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {

    /** The last cities saved, none if there aren't any or if they can't be read. */
    suspend fun load(): List<City>

    /** Does its best: failing to save must not prevent from showing the cities. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            cityJson.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        write(cityJson.encodeToString(cities))
    }

    /** Replaces the file at once, so that a stop in the middle leaves the former cities. */
    @Synchronized
    private fun write(text: String) {
        try {
            val temporary = File(file.path + ".tmp")
            temporary.writeText(text)
            temporary.renameTo(file)
        } catch (_: IOException) {
            // The former cities stay
        }
    }
}
