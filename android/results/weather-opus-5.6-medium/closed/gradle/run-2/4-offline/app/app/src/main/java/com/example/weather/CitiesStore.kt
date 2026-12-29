package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Keeps the last cities received, even after the application is stopped. */
interface CitiesStore {
    /** The last cities saved, or null when there are none. */
    suspend fun load(): List<City>?

    suspend fun save(cities: List<City>)
}

/** Stores the cities as JSON in [file]. Only a convenience: a file that can't be read or written is no error. */
class FileCitiesStore(private val file: File) : CitiesStore {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City>? = withContext(Dispatchers.IO) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        try {
            write(json.encodeToString(cities))
        } catch (_: IOException) {
            // The cities are still on screen; they will be saved again by the next request.
        }
    }

    /** Replaces the file at once, so that being stopped half-way leaves the previous one intact. */
    @Synchronized
    private fun write(text: String) {
        val temporary = File(file.path + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(file)) throw IOException("Can't replace $file")
    }
}
