package com.example.weather

import android.app.Application
import java.io.File

class WeatherApplication : Application() {

    /** Replaced by the tests of the screen. */
    var citySource: CitySource = HttpCitySource(CITIES_URL)

    /** Replaced by the tests of the screen. */
    lateinit var cityStore: CityStore

    /** How many cities this edition shows. */
    val maxCities: Int = BuildConfig.MAX_CITIES

    override fun onCreate() {
        super.onCreate()
        cityStore = FileCityStore(File(filesDir, "cities.json"))
    }

    private companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
