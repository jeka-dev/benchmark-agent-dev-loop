package com.example.weather

import android.app.Application
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Holds what the screen depends on. Open, so that tests can replace the source of the cities. */
open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy {
        val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
        HttpCitySource(client, CITIES_URL.toHttpUrl())
    }

    val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    companion object {
        /** From an emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
