package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for when the app is opened without connection. */
interface CityStore {

    /** The last cities saved, or an empty list if there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** Storage problems are never fatal: the app then works as if nothing was saved. */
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

    override suspend fun save(cities: List<City>) = access {
        try {
            // Written aside, then renamed: if the app is stopped meanwhile, the former file is intact
            val newFile = File(file.path + ".new")
            newFile.writeText(json.encodeToString(cities))
            if (!newFile.renameTo(file)) newFile.delete()
        } catch (_: IOException) {
            // The cities are still shown, only not kept
        }
        Unit
    }

    private suspend fun <T> access(action: () -> T): T = mutex.withLock { withContext(Dispatchers.IO) { action() } }
}
