package com.example.weather

import android.app.Application

/** Holds what the screen depends on, so that tests can replace it. */
open class WeatherApplication : Application() {
    open val citySource: CitySource by lazy { HttpCitySource() }
}
