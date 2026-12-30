package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {
    open val citiesSource: CitiesSource by lazy { HttpCitiesSource("http://10.0.2.2:8099/cities") }
}
