package com.example.weather

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {

    /** The last cities saved, or none if there aren't any that can be read. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

class FileCityStore(file: File) : CityStore {

    // Written entirely or not at all, even if the application is stopped meanwhile.
    private val file = AtomicFile(file)

    // One access at a time, in the order of the calls.
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            Json.decodeFromString<List<City>>(file.readFully().decodeToString())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        val bytes = Json.encodeToString(cities).encodeToByteArray()
        try {
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (_: IOException) {
                file.failWrite(stream)
            }
        } catch (_: IOException) {
            // Storage full, for example: the cities received are still shown.
        }
    }
}
