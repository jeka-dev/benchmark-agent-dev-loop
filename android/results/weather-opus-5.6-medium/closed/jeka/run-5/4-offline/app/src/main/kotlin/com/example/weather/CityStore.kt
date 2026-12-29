package com.example.weather

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {
    /** The last cities saved, none if there are not any, or if they cannot be read. */
    suspend fun load(): List<City>

    /** Replaces the cities saved. A failure is ignored: the cities are only missing at a next start offline. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>): Unit = withContext(Dispatchers.IO) {
        try {
            // Written aside, then renamed: a stop in the middle leaves the former cities readable.
            val temporary = File(file.path + ".tmp")
            FileOutputStream(temporary).use {
                it.write(json.encodeToString(cities).toByteArray())
                it.fd.sync()
            }
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: IOException) {
            // See CityStore.save
        }
    }
}
