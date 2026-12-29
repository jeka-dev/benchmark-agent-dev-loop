package com.example.weather

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next start of the application. */
interface CityStore {
    /** The last cities saved, or none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** The cities are only a copy of those of the server: a file that cannot be read or written is not an error. */
class FileCityStore(
    private val file: File,
    // One thread at a time, so that the last cities saved are those that stay.
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    /** Goes to its end even when the screen is closed, and never leaves a file half written. */
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        try {
            val written = File(file.path + ".tmp")
            FileOutputStream(written).use {
                it.write(json.encodeToString(cities).toByteArray())
                it.fd.sync()
            }
            Files.move(written.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
        }
    }
}
