package com.example.weather

/** The editions of the application. The build sets the current one in `BuildConfig.EDITION`. */
enum class Edition(private val maxCities: Int) {
    FREE(3),
    PAID(Int.MAX_VALUE);

    /** The cities this edition shows, out of the whole ordered list. */
    fun shown(cities: List<City>): List<City> = cities.take(maxCities)

    fun hidesSome(cities: List<City>): Boolean = cities.size > maxCities
}
