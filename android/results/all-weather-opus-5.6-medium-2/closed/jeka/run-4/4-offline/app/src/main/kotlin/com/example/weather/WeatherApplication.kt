package com.example.weather

import android.app.Application
import okhttp3.OkHttpClient
import java.io.File
import java.time.Duration

/** Open, for the tests of the screen to replace the server and the storage. */
open class WeatherApplication : Application() {

    open val api: WeatherApi by lazy {
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(15)).build()
        HttpWeatherApi(client, CITIES_URL)
    }

    open val store: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
