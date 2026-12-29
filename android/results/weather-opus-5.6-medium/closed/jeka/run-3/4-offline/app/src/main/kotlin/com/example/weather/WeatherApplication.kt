package com.example.weather

import android.app.Application
import java.io.File

class WeatherApplication : Application() {
    val citySource: CitySource by lazy { CityClient("http://10.0.2.2:8099/cities") }
    val cityStore: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
