package com.example.weather

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {
    /** The last cities saved, or an empty list. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** Neither a full disk nor a damaged file is worth an error: the server has the cities. */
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

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) { write(cities) }

    /** Goes through another file, so that being stopped halfway does not lose the previous cities. */
    @Synchronized
    private fun write(cities: List<City>) {
        try {
            val partial = File(file.path + ".partial")
            partial.writeText(Json.encodeToString(cities))
            partial.renameTo(file)
        } catch (_: IOException) {
            // The previous cities stay.
        }
    }
}
