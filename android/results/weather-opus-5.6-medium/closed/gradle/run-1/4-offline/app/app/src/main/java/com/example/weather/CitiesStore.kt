package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application is opened. */
interface CitiesStore {
    /** The last cities saved, or none when there are not any. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** Being unable to read or write the file is not an error: the application then works without it. */
class FileCitiesStore(private val file: File) : CitiesStore {

    private val mutex = Mutex()

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>): Unit = withContext(NonCancellable + Dispatchers.IO) {
        mutex.withLock {
            try {
                // Written aside then renamed, so that the file is always complete, even if the application is killed.
                val temporary = File(file.path + ".tmp")
                temporary.writeText(Json.encodeToString(cities))
                temporary.renameTo(file)
            } catch (_: IOException) {
            }
        }
    }
}
