package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {
    /** The cities last saved, or none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** Losing the file is harmless, so the failures to read it or to write it are ignored. */
class FileCityStore(private val file: File) : CityStore {

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        try {
            write(Json.encodeToString(cities))
        } catch (_: IOException) {
        }
    }

    /** Replaces the file at once: it stays whole if the application is stopped meanwhile. */
    @Synchronized
    private fun write(text: String) {
        val newFile = File("${file.path}.new")
        newFile.writeText(text)
        Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }
}
