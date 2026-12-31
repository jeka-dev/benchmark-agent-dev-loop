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
import java.nio.file.StandardCopyOption

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {

    /** The last cities saved, none if there aren't any or if they can't be read. */
    suspend fun load(): List<City>

    /** Best effort: a device without free space still shows the weather. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun load(): List<City> = access {
        try {
            if (file.exists()) json.decodeFromString<List<City>>(file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>): Unit = access {
        try {
            // Through another file: stopping the application meanwhile must not leave half of a list
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            // The former list stays
        }
    }

    private suspend fun <T> access(block: () -> T): T =
        mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
