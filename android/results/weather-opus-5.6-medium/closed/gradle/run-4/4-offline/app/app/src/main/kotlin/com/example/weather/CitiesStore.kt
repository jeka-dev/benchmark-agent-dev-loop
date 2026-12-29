package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application is opened without connection. */
interface CitiesStore {
    /** The last cities kept; empty when there are none, or when they cannot be read. */
    suspend fun load(): List<City>

    /** Replaces the cities kept. When they cannot be written, the previous ones stay. */
    suspend fun save(cities: List<City>)
}

class FileCitiesStore(private val file: File) : CitiesStore {

    private val mutex = Mutex()

    override suspend fun load(): List<City> = locked {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = locked {
        try {
            // Through another file, so that being stopped while writing does not lose the previous cities.
            val written = File(file.path + ".new")
            written.writeText(Json.encodeToString(cities))
            Files.move(written.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } catch (_: IOException) {
            // The cities are on screen all the same.
        }
    }

    private suspend fun <T> locked(block: () -> T): T =
        mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
