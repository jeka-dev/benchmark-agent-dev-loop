package com.example.weather

/** The edition of the application; each build sets its own in `BuildConfig.EDITION`. */
enum class Edition(private val maxCities: Int) {
    FREE(maxCities = 3),
    PAID(maxCities = Int.MAX_VALUE);

    /** The cities this edition shows, among [cities] in the order of the list. */
    fun shownAmong(cities: List<City>): List<City> = cities.take(maxCities)
}
