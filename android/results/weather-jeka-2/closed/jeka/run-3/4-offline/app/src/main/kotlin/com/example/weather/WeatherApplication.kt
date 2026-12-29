package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {

    /** Replaced in the tests of the screen. */
    open val citySource: CitySource by lazy { HttpCitySource() }

    /** Replaced in the tests of the screen. */
    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }

    /** How many cities this edition shows at most. */
    open val maxCities: Int get() = BuildConfig.MAX_CITIES
}
