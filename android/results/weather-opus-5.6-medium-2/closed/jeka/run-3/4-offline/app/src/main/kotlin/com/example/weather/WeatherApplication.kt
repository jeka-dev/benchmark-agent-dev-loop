package com.example.weather

import android.app.Application
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.time.Duration

open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy {
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(10)).build()
        HttpCitySource(client, CITIES_URL.toHttpUrl())
    }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    /** How many cities this edition shows. */
    open val maxCities: Int = BuildConfig.MAX_CITIES

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
