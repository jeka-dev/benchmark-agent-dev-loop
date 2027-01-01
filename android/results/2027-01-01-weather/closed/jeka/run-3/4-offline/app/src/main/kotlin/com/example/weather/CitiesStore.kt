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
interface CitiesStore {
    /** The last cities saved, or an empty list. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** The cities are only a copy of what the server has: a file that can't be read or written is not an error. */
class FileCitiesStore(private val file: File) : CitiesStore {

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

    override suspend fun save(cities: List<City>) = access {
        try {
            // Through a temporary file: stopping the application while it writes doesn't lose the former cities
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
        }
    }

    private suspend fun <T> access(block: () -> T): T = mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
