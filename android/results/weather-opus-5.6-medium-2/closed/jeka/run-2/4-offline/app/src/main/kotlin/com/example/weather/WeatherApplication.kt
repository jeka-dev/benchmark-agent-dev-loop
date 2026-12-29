package com.example.weather

import android.app.Application
import java.io.File

/** Holds what the screen depends on, so that the tests can replace it. */
open class WeatherApplication : Application() {

    open val citiesSource: CitiesSource by lazy { CitiesClient() }

    open val citiesStore: CitiesStore by lazy { CitiesFile(File(filesDir, "cities.json")) }
}
