package com.example.weather

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Keeps the last cities received, also when the app is stopped. */
interface CityStore {

    /** The last cities saved: none if there are none, or if they can't be read. */
    suspend fun load(): List<City>

    /** Does its best: a failure, as a full disk, is not reported. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    private val mutex = Mutex()

    override suspend fun load(): List<City> = access {
        try {
            if (file.exists()) parseCities(file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: IllegalArgumentException) { // not the expected JSON
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = access {
        try {
            // In two steps, so that the file is always complete, even if the app is killed meanwhile
            val newFile = File(file.path + ".new")
            newFile.writeText(cities.toJson())
            Files.move(newFile.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } catch (_: IOException) {
            // The former cities remain
        }
    }

    private suspend fun <T> access(block: () -> T): T =
        mutex.withLock { withContext(Dispatchers.IO) { block() } }
}
