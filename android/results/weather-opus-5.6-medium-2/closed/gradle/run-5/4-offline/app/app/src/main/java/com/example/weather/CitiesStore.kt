package com.example.weather

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Keeps the last cities received, after the application is stopped. */
interface CitiesStore {
    /** The last cities saved; none when there are none, or when they cannot be read. */
    suspend fun load(): List<City>

    /** Replaces the cities. A failure is ignored: the former ones stay. */
    suspend fun save(cities: List<City>)
}

class FileCitiesStore(
    private val file: File,
    // One at a time, so that the last cities saved are the ones that stay.
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : CitiesStore {

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            if (file.exists()) CitiesJson.decodeFromString(file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        // Written aside then moved, so that being stopped halfway does not lose the former ones.
        val partial = File(file.path + ".tmp")
        try {
            FileOutputStream(partial).use {
                it.write(CitiesJson.encodeToString(cities).toByteArray())
                it.fd.sync()
            }
            Files.move(partial.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } catch (_: IOException) {
            // The cities are on screen; they are only missing from the next start.
        }
    }
}
