package com.example.weather

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {
    /** The cities last saved, or none when there are none, or they cannot be read. */
    suspend fun load(): List<City>

    /** Saves [cities] if possible: a failure only means that they will not be there next time. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(
    private val file: File,
    // One at a time, so that the last cities to be saved are the ones that stay.
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : CityStore {

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            if (file.exists()) Json.decodeFromString<List<City>>(file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    // Not cancellable: cities that were shown are saved, even if the screen is closed just after.
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        try {
            // Written aside, then moved: a write that is interrupted leaves the former cities intact.
            val temporary = File(file.path + ".tmp")
            FileOutputStream(temporary).use {
                it.write(Json.encodeToString(cities).toByteArray())
                it.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            Unit
        } catch (_: IOException) {
        }
    }
}
