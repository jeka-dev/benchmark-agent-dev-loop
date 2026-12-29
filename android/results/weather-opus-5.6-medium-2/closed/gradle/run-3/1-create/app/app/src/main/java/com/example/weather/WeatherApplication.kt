package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {
    open val citySource: CitySource by lazy { HttpCitySource() }
}
