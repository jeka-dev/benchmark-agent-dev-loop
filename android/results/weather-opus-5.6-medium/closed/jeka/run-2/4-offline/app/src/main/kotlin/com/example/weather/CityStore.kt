package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException

/** Keeps the last cities received, for the next time the application is opened. */
interface CityStore {

    /** The last cities saved, or an empty list when there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/** A file that cannot be read or written never prevents the application from showing what the server answers. */
class FileCityStore(private val file: File) : CityStore {

    /** One access at a time, in the order of the calls. */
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

    /** Writes aside, then renames: the application can be stopped meanwhile without losing the former cities. */
    override suspend fun save(cities: List<City>): Unit = withContext(dispatcher) {
        try {
            val newFile = File(file.path + ".new")
            newFile.writeText(cityJson.encodeToString(cities))
            newFile.renameTo(file)
        } catch (_: IOException) {
            // The former cities stay in the file
        }
    }
}
