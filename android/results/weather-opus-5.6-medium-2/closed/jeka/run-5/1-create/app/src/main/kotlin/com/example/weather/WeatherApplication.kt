package com.example.weather

import android.app.Application

/** Provides the source of the cities, which the tests replace. */
open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
