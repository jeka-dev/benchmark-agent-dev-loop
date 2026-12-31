package com.example.weather

import android.app.Application

open class WeatherApplication : Application() {

    /** Replaced in the tests of the screen. */
    open val weatherSource: WeatherSource by lazy { HttpWeatherSource() }
}
