package com.example.weather

import android.app.Application
import java.io.File

/** Holds what the screen depends on, so that tests can replace it. */
open class WeatherApplication : Application() {

    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    open val edition: Edition get() = Edition.current

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
