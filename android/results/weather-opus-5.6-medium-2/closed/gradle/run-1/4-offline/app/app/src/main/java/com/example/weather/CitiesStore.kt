package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application is opened. */
interface CitiesStore {
    /** The last cities saved; none when there are none, or when they cannot be read. */
    suspend fun load(): List<City>

    /** Saves the cities if possible: they are only a copy, so a failure is not reported. */
    suspend fun save(cities: List<City>)
}

class FileCitiesStore(private val file: File) : CitiesStore {

    override suspend fun load(): List<City> = withContext(oneAtATime) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>): Unit = withContext(oneAtATime) {
        try {
            // Written aside, then moved: a process killed meanwhile leaves the previous cities.
            val temporary = File(file.path + ".tmp")
            temporary.writeText(Json.encodeToString(cities))
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: IOException) {
        }
    }

    private companion object {
        /** Shared by all the stores, so that reads and writes of the file happen in order. */
        val oneAtATime = Dispatchers.IO.limitedParallelism(1)
    }
}
