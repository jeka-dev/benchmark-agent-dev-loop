package com.example.weather

import android.app.Application
import java.io.File

/** Its properties are replaced by the tests of the screen. */
class WeatherApp : Application() {

    var api: WeatherApi = HttpWeatherApi()
    lateinit var store: CityStore

    override fun onCreate() {
        super.onCreate()
        store = FileCityStore(File(filesDir, "cities.json"))
    }
}
