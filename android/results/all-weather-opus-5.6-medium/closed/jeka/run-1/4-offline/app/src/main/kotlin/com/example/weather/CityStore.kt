package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application is opened. */
interface CityStore {

    /** The last cities saved, or none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** A missing or damaged file, or a full disk, only means that no city is remembered. */
class FileCityStore(
    private val file: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CityStore {

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    /** Not cancellable: what has been shown is remembered, even if the screen is closed right after. */
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        try {
            write(Json.encodeToString(cities))
        } catch (_: IOException) {
            // The cities are on screen anyway.
        }
    }

    /** Through a temporary file: the application may be stopped at any time. */
    @Synchronized
    private fun write(text: String) {
        val temporary = File(file.path + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(file)) throw IOException("Can't write $file")
    }
}
