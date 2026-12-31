package com.example.weather

import android.app.Application
import java.io.File

open class WeatherApplication : Application() {
    open val citiesSource: CitiesSource by lazy { HttpCitiesSource("http://10.0.2.2:8099/cities") }
    open val citiesStore: CitiesStore by lazy { FileCitiesStore(File(filesDir, "cities.json")) }
}
