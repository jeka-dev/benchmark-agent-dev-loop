package com.example.weather

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the app is opened. */
interface CityStore {

    /** The last cities saved, empty if there are none. */
    suspend fun load(): List<City>

    suspend fun save(cities: List<City>)
}

/**
 * Keeps the cities in a file. It is only a copy of what the server said: failing to read or to write it
 * is not an error for the user.
 */
class FileCityStore(file: File) : CityStore {

    private val file = AtomicFile(file)

    // One access at a time, in order: the last cities saved are the ones that stay
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<City> = withContext(dispatcher) {
        try {
            json.decodeFromString<List<City>>(file.readFully().decodeToString())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(dispatcher) {
        try {
            val stream = file.startWrite()
            try {
                stream.write(json.encodeToString(cities).encodeToByteArray())
                file.finishWrite(stream)
            } catch (e: IOException) {
                file.failWrite(stream)
                throw e
            }
        } catch (_: IOException) {
            // The former cities stay in the file
        }
    }
}
