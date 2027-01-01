package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Keeps the last cities received, to show them without connection, even after the application was stopped. */
interface CityStore {

    /** The last cities saved, or an empty list if there are none that can be read. */
    suspend fun load(): List<City>

    /** Does nothing if the cities can't be saved: this must not prevent from showing them. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(private val file: File) : CityStore {

    override suspend fun load(): List<City> = withContext(Dispatchers.IO) {
        try {
            parseCities(file.readText())
        } catch (_: IOException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    override suspend fun save(cities: List<City>) = withContext(Dispatchers.IO) { write(cities.toJson()) }

    /** Through another file, so that the application can be stopped at any time without damaging the saved one. */
    @Synchronized
    private fun write(text: String) {
        try {
            val temporary = File(file.path + ".tmp")
            temporary.writeText(text)
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: IOException) {
            // The former cities stay saved
        }
    }
}
