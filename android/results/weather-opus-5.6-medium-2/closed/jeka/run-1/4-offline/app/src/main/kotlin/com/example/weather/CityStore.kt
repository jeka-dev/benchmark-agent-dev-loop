package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {
    /** The last cities saved, or none when there are none or they can't be read. */
    suspend fun load(): List<City>

    /** Does nothing when the cities can't be written: they are only a copy. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                json.decodeFromString<List<City>>(file.readText())
            } catch (_: IOException) {
                emptyList()
            } catch (_: SerializationException) {
                emptyList()
            }
        }
    }

    /** Not cancellable, and replaces the file at once: it is never left half written. */
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + Dispatchers.IO) {
        mutex.withLock {
            try {
                val written = File(file.path + ".tmp")
                written.writeText(json.encodeToString(cities))
                Files.move(written.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: IOException) {
            }
            Unit
        }
    }
}
