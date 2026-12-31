package com.example.weather

import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Keeps the last cities received, even after the application was stopped. */
interface CityStore {

    /** The last cities saved. Empty if there are none, or if they cannot be read. */
    suspend fun load(): List<City>

    /** Does nothing if the cities cannot be saved: the application works without them. */
    suspend fun save(cities: List<City>)
}

class FileCityStore(file: File) : CityStore {

    // An interrupted write leaves the former content
    private val file = AtomicFile(file)

    // Writes one list at a time, in the order of the calls
    private val mutex = Mutex()

    override suspend fun load(): List<City> = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                parseCities(file.readFully().decodeToString())
            } catch (_: IOException) {
                emptyList() // Nothing saved yet
            } catch (e: SerializationException) {
                Log.w(TAG, "The saved cities are ignored", e)
                emptyList()
            }
        }
    }

    override suspend fun save(cities: List<City>): Unit = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                write(formatCities(cities).encodeToByteArray())
            } catch (e: IOException) {
                Log.w(TAG, "The cities cannot be saved", e)
            }
        }
    }

    private fun write(bytes: ByteArray) {
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
    }

    private companion object {
        const val TAG = "CityStore"
    }
}
