package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application is opened. */
interface CityStore {
    /** The last cities saved, or an empty list if there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** A file that can't be read or written is not an error: the cities are only missing at the next start. */
class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                if (file.exists()) json.decodeFromString<List<City>>(file.readText()) else emptyList()
            } catch (_: IOException) {
                emptyList()
            } catch (_: SerializationException) {
                emptyList()
            }
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                // Through a second file, so that a process killed meanwhile never leaves half a list.
                val newFile = File(file.path + ".new")
                newFile.writeText(json.encodeToString(cities))
                if (!newFile.renameTo(file)) newFile.delete()
            } catch (_: IOException) {
            }
            Unit
        }
    }
}
