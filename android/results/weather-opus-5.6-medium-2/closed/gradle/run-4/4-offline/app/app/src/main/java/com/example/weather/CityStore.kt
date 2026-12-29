package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {
    /** The cities saved last, none when there are none or they cannot be read. */
    suspend fun load(): List<City>

    /** Replaces the cities saved. A failure to do so is ignored: the former ones stay. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    // One access at a time, in the order they are asked.
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            cityJson.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        try {
            // The file is replaced at once: stopping the application meanwhile cannot damage it.
            val written = File(file.path + ".tmp")
            written.writeText(cityJson.encodeToString(cities))
            Files.move(written.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } catch (_: IOException) {
        }
    }
}
