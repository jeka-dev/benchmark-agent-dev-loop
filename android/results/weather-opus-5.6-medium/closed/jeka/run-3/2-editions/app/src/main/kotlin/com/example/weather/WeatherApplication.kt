package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {
    open val citySource: CitySource by lazy { CityClient("http://10.0.2.2:8099/cities") }
}
