package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {
    open val citySource: CitySource by lazy { HttpCitySource() }
    open val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
