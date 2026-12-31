package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {
    /** The last cities saved, empty if there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/**
 * Stores the cities in a file. It is only a copy of what the server sent, so a file that can't be read or written is
 * not an error for the user.
 *
 * @param dispatcher runs one task at a time, for the last save to win.
 */
class FileCityStore(
    private val file: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            if (file.exists()) json.decodeFromString<List<City>>(file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        try {
            // Through another file: an application stopped while writing keeps the former cities
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
        }
    }
}
