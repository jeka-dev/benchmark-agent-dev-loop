package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {

    /** The last cities saved, or an empty list when there are none, or when they can't be read. */
    suspend fun load(): List<City>

    /** Does nothing when the cities can't be saved: they are still shown. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    // One access at a time, in the order of the calls
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            Json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        try {
            // Through another file: if the application is killed meanwhile, the former cities stay
            val newFile = File(file.path + ".new")
            newFile.writeText(Json.encodeToString(cities))
            Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
        }
        Unit
    }
}
