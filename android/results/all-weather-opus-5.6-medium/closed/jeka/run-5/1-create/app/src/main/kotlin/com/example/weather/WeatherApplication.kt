package com.example.weather

import android.app.Application

class WeatherApplication : Application() {

    /** Replaced by the tests. */
    var citySource: CitySource = HttpCitySource(CITIES_URL)

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
