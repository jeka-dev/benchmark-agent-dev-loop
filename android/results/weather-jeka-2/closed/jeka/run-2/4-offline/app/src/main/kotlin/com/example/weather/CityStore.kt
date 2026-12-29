package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, even when the application is stopped. */
interface CityStore {

    /** The last cities saved, or none when there are none that can be read. */
    suspend fun load(): List<City>

    /** Best effort: a failure to write is not an error for the user, who has the cities on screen. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }

    /** One access at a time, in the order of the calls. */
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>): Unit = withContext(dispatcher) {
        // Through another file, to never leave a half-written one if the application is stopped meanwhile
        val temporary = File(file.path + ".tmp")
        try {
            temporary.writeText(json.encodeToString(cities))
            temporary.renameTo(file)
        } catch (_: IOException) {
            temporary.delete()
        }
    }
}
