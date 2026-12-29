package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Keeps the last cities received, for when the application is opened without connection. */
interface CityStore {

    /** The last cities saved, or none if there aren't any that can be read. */
    suspend fun load(): List<City>

    /** Doesn't fail: cities that can't be saved can still be shown. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            json.decodeFromString<List<City>>(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                // Written aside, then renamed: being stopped meanwhile doesn't lose the former cities.
                val temporary = File(file.path + ".tmp")
                FileOutputStream(temporary).use {
                    it.write(json.encodeToString(cities).toByteArray())
                    it.fd.sync()
                }
                Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: IOException) {
                // The former cities stay.
            }
        }
        Unit
    }
}
