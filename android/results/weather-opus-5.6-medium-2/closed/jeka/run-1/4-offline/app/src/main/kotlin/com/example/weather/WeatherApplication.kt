package com.example.weather

import android.app.Application
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/** From an Android emulator, 10.0.2.2 is the machine that runs it. */
const val CITIES_URL = "http://10.0.2.2:8099/cities"

open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy {
        HttpCitySource(OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(), CITIES_URL)
    }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
