package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {

    /** Replaced in the tests of the screen. */
    open val citySource: CitySource by lazy { HttpCitySource() }

    /** How many cities this edition shows at most. */
    open val maxCities: Int get() = BuildConfig.MAX_CITIES
}
