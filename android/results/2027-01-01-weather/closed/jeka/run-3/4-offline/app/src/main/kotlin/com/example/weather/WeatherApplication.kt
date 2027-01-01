package com.example.weather

import android.app.Application
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** From an Android emulator, 10.0.2.2 is the machine that runs it. */
const val CITIES_URL = "http://10.0.2.2:8099/cities"

open class WeatherApplication : Application() {

    open val citiesSource: CitiesSource by lazy {
        val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
        CitiesApi(client, CITIES_URL.toHttpUrl())
    }

    open val citiesStore: CitiesStore by lazy { FileCitiesStore(File(filesDir, "cities.json")) }
}
