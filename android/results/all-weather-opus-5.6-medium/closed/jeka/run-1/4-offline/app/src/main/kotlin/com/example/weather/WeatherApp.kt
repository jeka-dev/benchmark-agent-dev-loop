package com.example.weather

import android.app.Application
import java.io.File

/** Holds what the screen depends on. Open for the tests to replace the server. */
open class WeatherApp : Application() {

    /** `10.0.2.2` is the machine that runs the emulator. */
    open val api: WeatherApi by lazy { HttpWeatherApi("http://10.0.2.2:8099") }

    open val store: CityStore by lazy { FileCityStore(File(filesDir, "cities.json")) }
}
