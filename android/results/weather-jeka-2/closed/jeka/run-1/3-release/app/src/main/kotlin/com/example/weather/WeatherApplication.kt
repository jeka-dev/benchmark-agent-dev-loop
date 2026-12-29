package com.example.weather

import android.app.Application

const val CITIES_URL = "http://10.0.2.2:8099/cities"

open class WeatherApplication : Application() {
    /** Replaced in the tests of the screen. */
    open val citySource: CitySource by lazy { HttpCitySource(CITIES_URL) }
}
