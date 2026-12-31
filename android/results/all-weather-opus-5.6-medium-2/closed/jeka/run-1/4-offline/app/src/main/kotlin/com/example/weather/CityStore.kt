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

/** Keeps the last cities received, even after the application was stopped. Never fails: it is only a fallback. */
interface CityStore {

    /** The last cities saved, or none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    /** One access at a time, in the order of the calls. */
    private val mutex = Mutex()

    private val json = Json { ignoreUnknownKeys = true }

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
            // Through another file: if the application is stopped meanwhile, the former cities stay readable.
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
            // As when the storage is full: the former cities stay.
        }
    }

    private suspend fun <T> access(block: () -> T): T =
        mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
