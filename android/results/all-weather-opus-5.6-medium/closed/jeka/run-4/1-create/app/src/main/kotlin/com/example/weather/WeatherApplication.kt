package com.example.weather

import android.app.Application

class WeatherApplication : Application() {

    /** Replaced by the tests of the screen. */
    var citySource: CitySource = HttpCitySource(CITIES_URL)

    private companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
