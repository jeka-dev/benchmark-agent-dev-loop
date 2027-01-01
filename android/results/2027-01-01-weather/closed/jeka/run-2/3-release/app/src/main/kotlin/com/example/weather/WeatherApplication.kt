package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {

    /** Replaced in the tests of the screen. */
    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }

    /** How many cities this edition shows, at most. */
    open val maxCities: Int = BuildConfig.MAX_CITIES

    companion object {
        /** From an emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
