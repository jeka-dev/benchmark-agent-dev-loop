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

/** Keeps the last cities received, for the next start of the application. */
interface CitiesStore {

    /** The cities last saved, or null when there are none, or when they can't be read. */
    suspend fun load(): List<City>?

    /** Does nothing when the cities can't be written: they are only a copy. */
    suspend fun save(cities: List<City>)
}

class FileCitiesStore(private val file: File) : CitiesStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun load(): List<City>? = access {
        try {
            if (file.exists()) json.decodeFromString<List<City>>(file.readText()) else null
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    override suspend fun save(cities: List<City>) = access {
        try {
            // Through another file, so that stopping the application meanwhile doesn't leave half of the cities.
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } catch (_: IOException) {
        }
    }

    private suspend fun <T> access(block: () -> T): T = mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
