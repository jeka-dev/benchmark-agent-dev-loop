package com.example.weather

import android.app.Application
import java.io.File

class WeatherApplication : Application() {

    /** Replaced by the tests of the screen. */
    var repository: CityRepository = HttpCityRepository("http://10.0.2.2:8099/cities")

    val store: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
