package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {
    /** Overridden by the tests, to run without network. */
    open val citiesSource: CitiesSource by lazy { HttpCitiesSource() }

    open val edition: Edition = Edition.current
}
