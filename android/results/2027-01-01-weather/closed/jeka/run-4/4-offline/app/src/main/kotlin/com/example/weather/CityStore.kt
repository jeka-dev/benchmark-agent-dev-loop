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
    /** The last cities saved, or none if there aren't any. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** Never fails: the application works without the saved cities, if the file is unreadable or the disk is full. */
class FileCityStore(private val file: File) : CityStore {

    /** One access at a time, in the order of the calls. */
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            Json.decodeFromString(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        try {
            // Through another file: if the application is killed meanwhile, the former cities are intact
            val newFile = File(file.path + ".new")
            newFile.writeText(Json.encodeToString(cities))
            Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
            // The former cities stay
        }
    }
}
