package com.example.weather

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the last cities received, for the next time the application starts. */
interface CityStore {

    /** The last cities saved, or none when they cannot be read. */
    suspend fun load(): List<City>

    /** Does its best: a failure only means that the cities are not kept. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex() // saves in the order of the calls

    override suspend fun load(): List<City> = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                json.decodeFromString<List<City>>(file.readText())
            } catch (_: IOException) {
                emptyList()
            } catch (_: SerializationException) {
                emptyList()
            }
        }
    }

    override suspend fun save(cities: List<City>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                // Through another file: if the application is killed meanwhile, the former cities remain.
                val temporary = File(file.path + ".tmp")
                FileOutputStream(temporary).use {
                    it.write(json.encodeToString(cities).toByteArray())
                    it.fd.sync()
                }
                Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: IOException) {
            }
            Unit
        }
    }
}
