package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even after the app is stopped. It never fails: at worst, it has no city. */
interface CityStore {

    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }

    /** One access at a time, in the order of the calls. */
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList() // Nothing saved yet
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    // Not cancellable: what was received is saved even if the user leaves the screen at once
    override suspend fun save(cities: List<City>) = withContext(NonCancellable + dispatcher) {
        try {
            // Through another file, so that a process killed in the middle leaves the former cities intact
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } catch (_: IOException) {
            // As when the disk is full: the cities are still on screen
        }
    }
}
