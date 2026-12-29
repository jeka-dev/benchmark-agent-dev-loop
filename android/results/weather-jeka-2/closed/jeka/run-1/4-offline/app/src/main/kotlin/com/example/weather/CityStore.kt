package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even after the application is stopped. */
interface CityStore {
    /** The last cities saved, or an empty list when there are none, or they can't be read. */
    suspend fun load(): List<City>

    /** Does nothing when the cities can't be written: they are only a copy. */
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

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) { write(json.encodeToString(cities)) }

    @Synchronized
    private fun write(text: String) {
        // The file is replaced at once: stopping the application meanwhile can't leave half of it
        val temporary = File(file.path + ".tmp")
        try {
            temporary.writeText(text)
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            temporary.delete()
        }
    }
}
