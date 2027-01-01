package com.example.weather

import android.app.Application

class WeatherApp : Application() {

    /** Replaced by the tests of the screen. */
    var api: WeatherApi = HttpWeatherApi()
}
