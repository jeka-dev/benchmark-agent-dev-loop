package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {

    // Both are replaced in the tests of the screen

    open val weatherSource: WeatherSource by lazy { HttpWeatherSource() }

    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
