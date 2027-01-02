package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {

    /** Replaced in the tests of the screen. */
    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    /** How many cities this edition shows, at most. */
    open val maxCities: Int = BuildConfig.MAX_CITIES

    companion object {
        /** From an emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
