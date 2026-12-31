package com.example.weather

import android.app.Application
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** From an Android emulator, 10.0.2.2 is the machine that runs it. */
const val CITIES_URL = "http://10.0.2.2:8099/cities"

open class WeatherApp : Application() {

    /** How many cities this edition shows. */
    open val maxCities: Int = BuildConfig.MAX_CITIES

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    open val citySource: CitySource by lazy {
        val client = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
        HttpCitySource(client, CITIES_URL.toHttpUrl())
    }
}
