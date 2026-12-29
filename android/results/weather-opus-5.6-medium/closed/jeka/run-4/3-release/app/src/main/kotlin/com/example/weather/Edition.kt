package com.example.weather

/** What the free and the paid editions show. The build selects one, see jeka.properties. */
enum class Edition(private val maxCities: Int) {
    FREE(3),
    PAID(Int.MAX_VALUE);

    /** The cities to show, among all of them in the order of the list. */
    fun shown(cities: List<City>): List<City> = cities.take(maxCities)

    /** Whether some cities are left out, which the paid edition would show. */
    fun leavesOut(cities: List<City>): Boolean = cities.size > maxCities

    companion object {
        val current: Edition = if (BuildConfig.ALL_CITIES) PAID else FREE
    }
}
