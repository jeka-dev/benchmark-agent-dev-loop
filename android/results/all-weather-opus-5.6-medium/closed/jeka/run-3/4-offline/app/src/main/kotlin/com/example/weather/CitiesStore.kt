package com.example.weather

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Keeps the last cities received, for the next starts of the application. */
interface CitiesStore {
    /** The last cities saved, or none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** An unreadable or unwritable [file] is not an error for the user: the cities are just not kept. */
class FileCitiesStore(
    private val file: File,
    // One access at a time, in the order of the calls
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : CitiesStore {

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    /** Replaces the file at once: stopping the application meanwhile leaves the former cities, not half of the new ones. */
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        val newFile = File(file.path + ".new")
        try {
            newFile.writeText(Json.encodeToString(cities))
            if (!newFile.renameTo(file)) newFile.delete()
        } catch (_: IOException) {
            newFile.delete()
        }
        Unit
    }
}
