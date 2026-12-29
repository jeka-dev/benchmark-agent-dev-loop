package com.example.weather

import android.app.Application
import java.io.File

/** Provides what the tests replace. */
open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    /** Depends on the edition: see jeka.properties. */
    open val maxCities: Int get() = BuildConfig.MAX_CITIES

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
