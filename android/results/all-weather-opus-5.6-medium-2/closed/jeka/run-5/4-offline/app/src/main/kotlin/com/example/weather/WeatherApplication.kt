package com.example.weather

import android.app.Application
import java.io.File

class WeatherApplication : Application() {

    /** Replaced by the tests of the screen, as [cityStore]. */
    var citySource: CitySource = HttpCitySource(CITIES_URL)

    lateinit var cityStore: CityStore

    override fun onCreate() {
        super.onCreate()
        cityStore = FileCityStore(File(filesDir, "cities.json"))
    }

    companion object {
        /** `10.0.2.2` is the machine that runs the emulator. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
