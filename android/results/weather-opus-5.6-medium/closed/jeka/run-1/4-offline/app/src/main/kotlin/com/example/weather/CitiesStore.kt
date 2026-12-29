package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Remembers the last cities received, even after the app was stopped. */
interface CitiesStore {
    /** The last cities saved, or an empty list if there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** The file is only a copy of what the server sent: failing to read or to write it is never an error for the user. */
class FileCitiesStore(private val file: File) : CitiesStore {

    // One access at a time, in order: the last cities saved are the ones that stay
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: IllegalArgumentException) { // Unreadable content
            emptyList()
        }
    }

    /** Completes even if the screen is closed meanwhile. */
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        try {
            // Through another file, so that the app stopped in the middle leaves the former cities intact
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
        }
    }
}
