package com.example.weather

import android.app.Application

class WeatherApplication : Application() {

    /** Replaced by the tests of the screen. */
    var repository: CityRepository = HttpCityRepository("http://10.0.2.2:8099/cities")
}
