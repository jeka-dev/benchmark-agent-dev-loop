package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The last cities received, kept while the application is stopped. */
interface SavedCities {
    /** Empty when no cities were saved, or when they cannot be read. */
    suspend fun load(): List<City>

    /** Does nothing when the cities cannot be written: they are only missing at the next start. */
    suspend fun save(cities: List<City>)
}

class CitiesFile(private val file: File) : SavedCities {

    /** Keeps the saves in the order they were asked for. */
    private val mutex = Mutex()

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                // Through another file, so that a save cut short leaves the previous cities intact.
                val temporary = File(file.path + ".tmp")
                temporary.writeText(Json.encodeToString(cities))
                Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING)
            } catch (_: IOException) {
            }
            Unit
        }
    }
}
