package com.example.weather

import android.app.Application
import java.io.File
import java.time.Duration
import okhttp3.OkHttpClient

open class WeatherApplication : Application() {

    /** `10.0.2.2` is the machine that runs the emulator. */
    protected open val citiesUrl: String = "http://10.0.2.2:8099/cities"

    val citiesStore: CitiesStore by lazy { FileCitiesStore(File(filesDir, "cities.json")) }

    val citiesSource: CitiesSource by lazy {
        CitiesClient(OkHttpClient.Builder().callTimeout(Duration.ofSeconds(10)).build(), citiesUrl)
    }
}
