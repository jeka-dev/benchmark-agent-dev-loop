package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {
    /** Overridden by the tests, to run without network. */
    open val citiesSource: CitiesSource by lazy { HttpCitiesSource() }

    open val citiesStore: CitiesStore by lazy { FileCitiesStore(File(filesDir, "cities.json")) }

    open val edition: Edition = Edition.current
}
