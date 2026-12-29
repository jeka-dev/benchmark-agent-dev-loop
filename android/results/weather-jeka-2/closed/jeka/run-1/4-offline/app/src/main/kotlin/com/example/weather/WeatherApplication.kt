package com.example.weather

import android.app.Application
import java.io.File

const val CITIES_URL = "http://10.0.2.2:8099/cities"

open class WeatherApplication : Application() {
    // Both are replaced in the tests of the screen
    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }
    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
