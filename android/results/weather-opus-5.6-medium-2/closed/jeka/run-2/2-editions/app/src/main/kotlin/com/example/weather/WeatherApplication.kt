package com.example.weather

import android.app.Application

/** Holds what the screen depends on, so that the tests can replace it. */
open class WeatherApplication : Application() {

    open val citiesSource: CitiesSource by lazy { CitiesClient() }
}
