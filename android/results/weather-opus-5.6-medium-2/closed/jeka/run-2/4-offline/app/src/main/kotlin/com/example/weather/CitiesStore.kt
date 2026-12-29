package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Remembers the last cities received, even after the application is stopped. */
interface CitiesStore {

    /** The last cities saved, or none. Never fails. */
    suspend fun load(): List<City>

    /** Never fails: at worst, the cities are not remembered. */
    suspend fun save(cities: List<City>)
}

class CitiesFile(private val file: File) : CitiesStore {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        synchronized(this@CitiesFile) {
            try {
                // Written aside, then moved: a stop in the middle doesn't damage the former cities.
                val temporary = File("${file.path}.tmp")
                temporary.writeText(json.encodeToString(cities))
                Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: IOException) {
                // The cities are still shown: only the next start without connection misses them.
            }
            Unit
        }
    }
}
